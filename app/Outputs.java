package local.pixelagent.codex;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.*;
import android.util.Base64;
import java.io.*;
import java.util.UUID;
import org.json.JSONObject;

/** Only temporary read grants for user-selected private copies. */
public class Outputs extends ContentProvider {
    static File directory(Context ctx){return new File(ctx.getCacheDir(),"outputs");}
    private File file(Uri uri){
        String key=uri.getLastPathSegment();
        if(key==null||!key.matches("[a-f0-9-]{36}\\.[a-zA-Z0-9]+"))throw new IllegalArgumentException();
        return new File(directory(getContext()),key);
    }
    public boolean onCreate(){return true;}
    public String getType(Uri u){
        String name=file(u).getName();
        String mime=MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(37).toLowerCase(java.util.Locale.ROOT));
        return mime==null?"application/octet-stream":mime;
    }
    public Cursor query(Uri u,String[] fields,String s,String[] args,String order){
        File f=file(u);
        String[] names=fields!=null?fields:new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor cur=new MatrixCursor(names);
        MatrixCursor.RowBuilder row=cur.newRow();
        for(String field:names)row.add(OpenableColumns.SIZE.equals(field)?Long.valueOf(f.length()):
            OpenableColumns.DISPLAY_NAME.equals(field)?u.getQueryParameter("name"):null);
        return cur;
    }
    public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
        if(!mode.equals("r")){
            if(!("w".equals(mode)||"rw".equals(mode)||"rwt".equals(mode)||"wt".equals(mode))||
                !u.toString().equals(getContext().getSharedPreferences("camera",0).getString("pending","")))throw new FileNotFoundException();
            return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.parseMode(mode));
        }
        return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}

    private static void play(MainActivity a,Uri uri,String name){
        android.widget.VideoView video=new android.widget.VideoView(a);
        android.widget.MediaController controls=new android.widget.MediaController(a);
        video.setMediaController(controls);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(a)
            .setTitle(name).setView(video).setPositiveButton("关闭",null).create();
        dialog.setOnDismissListener(d->video.stopPlayback());
        video.setOnErrorListener((player,what,extra)->{
            dialog.dismiss();a.js("toast('系统解码失败，请选择其他应用打开')");return true;
        });
        dialog.show();
        video.setVideoURI(uri);video.start();
    }
    static void open(MainActivity a,Link link,String cwd,String path,String action){
        boolean share="shareOut".equals(action);
        new Thread(()->{
            File file=null;
            try{
                File dir=directory(a);dir.mkdirs();
                File[] old=dir.listFiles();
                if(old!=null)for(File entry:old)if(entry.lastModified()<System.currentTimeMillis()-86400000L)entry.delete();
                JSONObject req=new JSONObject().put("op","output").put("cwd",cwd).put("path",path);
                JSONObject info=new JSONObject(link.exchange(req.toString())).getJSONObject("data");
                long size=info.getLong("size");
                if(size>dir.getUsableSpace()-16777216L)throw new IOException();
                String name=info.getString("name");
                file=new File(dir,UUID.randomUUID()+name.substring(name.lastIndexOf('.')));
                try(OutputStream out=new FileOutputStream(file)){
                    long offset=0;
                    while(offset<size){
                        JSONObject part=new JSONObject(link.exchange(req.put("offset",offset).toString())).getJSONObject("data");
                        if(!info.getString("stamp").equals(part.getString("stamp"))||part.getLong("size")!=size)throw new IOException();
                        byte[] data=Base64.decode(part.getString("data"),Base64.DEFAULT);
                        if(data.length==0)throw new EOFException();
                        out.write(data);offset+=data.length;
                    }
                }
                File local=file;
                Uri uri=new Uri.Builder().scheme("content").authority(a.getPackageName()+".outputs")
                    .appendPath(file.getName()).appendQueryParameter("name",name).build();
                String mime=a.getContentResolver().getType(uri);
                a.runOnUiThread(()->{
                    if(a.isDestroyed()||a.isFinishing()||!a.hasWindowFocus())return;
                    if("pdfOut".equals(action)&&name.toLowerCase().endsWith(".pdf")){
                        Viewer.pdf(a,local,name);return;
                    }
                    if("playOut".equals(action)&&(mime.startsWith("video/")||mime.startsWith("audio/"))){
                        play(a,uri,name);return;
                    }
                    Intent i=new Intent(share?Intent.ACTION_SEND:Intent.ACTION_VIEW);
                    if(share)i.setType(mime).putExtra(Intent.EXTRA_STREAM,uri);
                    else i.setDataAndType(uri,mime);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try{a.startActivity(Intent.createChooser(i,share?"分享副本":"打开副本"));}
                    catch(Exception ex){a.js("toast('没有可用的应用')");}
                });
            }catch(Exception ex){
                if(file!=null)file.delete();
                a.js("toast('文件不可用或已更改，请重新选择')");
            }
        },"output").start();
    }
}
