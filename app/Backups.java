package local.pixelagent.codex;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.security.keystore.*;
import android.webkit.JavascriptInterface;
import java.io.*;
import java.nio.file.*;
import java.security.KeyStore;
import java.util.*;
import java.util.zip.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

/** Private snapshots. Exported archives can only be opened by this installation. */
final class Backups {
    static final int EXPORT=108,IMPORT=109;
    static final int LIMIT=48*1024*1024;
    private final MainActivity a;
    private final File folder;
    private final SharedPreferences prefs;
    private File selected;
    private boolean restoring;
    volatile boolean waitForRead;
    Backups(MainActivity a){
        this.a=a;folder=new File(a.getFilesDir(),"backups");folder.mkdirs();
        prefs=a.getSharedPreferences("workspace",0);
    }
    private SecretKey key()throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        String alias="pixel.backup.v1";
        if(store.containsAlias(alias))return (SecretKey)store.getKey(alias,null);
        KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
          .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    private File file(String name){
        if(!name.matches("[0-9]{13}-[0-9a-f-]{36}\\.pcx"))throw new IllegalArgumentException();
        return new File(folder,name);
    }
    @JavascriptInterface public String list(){
        JSONArray result=new JSONArray();
        String[] names=folder.list();
        if(names!=null){
            Arrays.sort(names,Collections.reverseOrder());
            for(String n:names)if(n.endsWith(".pcx"))result.put(n);
        }
        return result.toString();
    }
    private Set<String> attachments(JSONObject state)throws Exception{
        Set<String> ids=new HashSet<>();
        JSONArray projects=state.getJSONArray("projects");
        projects.getJSONObject(state.getInt("pid"));
        for(int i=0;i<projects.length();i++){
            JSONObject p=projects.getJSONObject(i);
            JSONArray chats=p.getJSONArray("chats");
            for(int j=-1;j<chats.length();j++){
                JSONObject owner=j<0?p:chats.getJSONObject(j);
                if(owner.has("pending"))throw new IOException();
                JSONArray files=owner.optJSONArray("files");
                if(files!=null)for(int k=0;k<files.length();k++){
                    JSONObject f=files.getJSONObject(k);
                    if(f.has("id"))ids.add(f.getString("id"));
                }
            }
        }
        return ids;
    }
    synchronized String snapshot()throws Exception{
        String state=prefs.getString("state",null);
        byte[] json=state.getBytes("UTF-8");
        int size=json.length;
        if(size>LIMIT)throw new IOException();
        File output=file(System.currentTimeMillis()+"-"+UUID.randomUUID()+".pcx");
        File temp=File.createTempFile("backup",".tmp",folder);
        try{
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());
            try(OutputStream raw=new FileOutputStream(temp)){
                raw.write(cipher.getIV());
                try(ZipOutputStream zip=new ZipOutputStream(new CipherOutputStream(raw,cipher))){
                    zip.putNextEntry(new ZipEntry("workspace"));zip.write(json);zip.closeEntry();
                    for(String id:attachments(new JSONObject(state))){
                        File f=Picker.draft(a,id);
                        if(f.length()>LIMIT-size)throw new IOException();
                        size+=f.length();
                        zip.putNextEntry(new ZipEntry(id));Files.copy(f.toPath(),zip);zip.closeEntry();
                    }
                }
            }
            Files.move(temp.toPath(),output.toPath());
            return output.getName();
        }finally{temp.delete();}
    }
    synchronized void restore(InputStream stream)throws Exception{
        byte[] all=stream.readNBytes(LIMIT+1048577);
        if(all.length<28||all.length>LIMIT+1048576)throw new IOException();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,all,0,12));
        byte[] clear=cipher.doFinal(all,12,all.length-12);
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(clear))){
            if(!"workspace".equals(zip.getNextEntry().getName()))throw new IOException();
            byte[] json=zip.readNBytes(LIMIT+1);
            if(json.length>LIMIT)throw new IOException();
            String state=new String(json,"UTF-8");
            Set<String> ids=attachments(new JSONObject(state));
            snapshot();
            ZipEntry entry;
            int remaining=LIMIT-json.length;
            while((entry=zip.getNextEntry())!=null){
                if(!ids.remove(entry.getName()))throw new IOException();
                byte[] data=zip.readNBytes(remaining+1);
                remaining-=data.length;
                if(remaining<0)throw new IOException();
                File f=Picker.draft(a,entry.getName());
                if(!f.exists())Files.write(f.toPath(),data,StandardOpenOption.CREATE_NEW);
                else if(!Arrays.equals(data,Files.readAllBytes(f.toPath())))throw new IOException();
            }
            if(!ids.isEmpty())throw new IOException();
            waitForRead=true;
            if(!prefs.edit().putString("state",state).commit()){waitForRead=false;throw new IOException();}
        }
    }
    @JavascriptInterface public void save(){
        new Thread(()->{
            try{snapshot();a.js("backupFinished(true)");}
            catch(Exception e){a.js("backupFinished(false)");}
        },"backup").start();
    }
    @JavascriptInterface public void open(String name,String action){
        a.runOnUiThread(()->{
            if(!a.hasWindowFocus()||restoring)return;
            if("import".equals(action)){
                a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),IMPORT);
                return;
            }
            selected=file(name);
            if("export".equals(action)){
                a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream")
                    .putExtra(Intent.EXTRA_TITLE,name),EXPORT);
            }else if("restore".equals(action))confirm(Uri.fromFile(selected));
        });
    }
    void result(int code,Intent data){
        if(data==null||data.getData()==null||!"content".equals(data.getData().getScheme()))return;
        Uri uri=data.getData();
        if(code==IMPORT){confirm(uri);return;}
        File file=selected;
        new Thread(()->{
            try(OutputStream out=a.getContentResolver().openOutputStream(uri,"wt")){
                Files.copy(file.toPath(),out);out.flush();a.js("toast('已导出加密备份')");
            }catch(Exception e){a.js("toast('导出失败')");}
        },"export").start();
    }
    private void confirm(Uri uri){
        AppSheet sheet=new AppSheet(a,"恢复工作台？",null,0);
        sheet.setMessage("将先备份当前配置和草稿，然后恢复所选备份。Codex 历史及项目文件保持不变。");
        sheet.action("取消",false,sheet::dismiss);
        sheet.action("备份并恢复",true,()->{
             sheet.dismiss();
             if(restoring)return;
             restoring=true;
             a.page.setEnabled(false);
             new Thread(()->{
                try(InputStream stream=a.getContentResolver().openInputStream(uri)){
                    restore(stream);
                    a.runOnUiThread(()->{a.page.setEnabled(true);a.reloadWorkspace();restoring=false;});
                }catch(Exception e){a.runOnUiThread(()->{
                    a.page.setEnabled(true);restoring=false;a.js("toast('恢复失败，请检查备份、可用空间与当前安装')");
                });}
             },"restore").start();
         });
        sheet.show();
    }
}
