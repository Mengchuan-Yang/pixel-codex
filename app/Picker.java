package local.pixelagent.codex;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Base64;
import java.io.*;
import java.util.ArrayList;
import org.json.JSONObject;

final class Picker {
    static final int CAMERA=22, PHOTO=23, FILE=24, GROUP=25;
    final MainActivity a;
    Picker(MainActivity a) { this.a=a; }

    void open(String kind) {
        try {
            if(kind.equals("group")){
                group(null);
            } else if (kind.equals("camera")) {
                File dir=Outputs.directory(a);dir.mkdirs();
                Uri dest=new Uri.Builder().scheme("content").authority(a.getPackageName()+".outputs")
                    .appendPath(java.util.UUID.randomUUID()+".jpg").appendQueryParameter("name","Camera.jpg").build();
                a.getSharedPreferences("camera",0).edit().putString("pending",dest.toString()).commit();
                a.startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT,dest)
                    .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION), CAMERA);
            } else {
                boolean photo = kind.equals("photos");
                if(!photo&&!kind.equals("file"))throw new IllegalArgumentException();
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(photo?"image/*":"*/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
                a.startActivityForResult(i, photo?PHOTO:FILE);
            }
        } catch (RuntimeException ex) {
            a.js("picked(null,'未找到可用的系统应用')");
        }
    }

    void group(Intent share){
        Intent i=new Intent(share==null?Intent.ACTION_MAIN:share.getAction())
            .setClassName("local.pixelagent.photolink","local.pixelagent.photolink.Share");
        if(share!=null){
            ArrayList<Uri> list=new ArrayList<>();
            if(share.getClipData()!=null)for(int j=0;j<share.getClipData().getItemCount();j++){
                Uri u=share.getClipData().getItemAt(j).getUri();
                if(u!=null)list.add(u);
            }
            if(list.isEmpty()){
                if(Intent.ACTION_SEND_MULTIPLE.equals(share.getAction())){
                    ArrayList<Uri> streams=share.getParcelableArrayListExtra(Intent.EXTRA_STREAM,Uri.class);
                    if(streams!=null)list.addAll(streams);
                }else list.add(share.getParcelableExtra(Intent.EXTRA_STREAM,Uri.class));
            }
            if(list.isEmpty()||list.size()>200)throw new IllegalArgumentException();
            for(Uri u:list)if(u==null||!"content".equals(u.getScheme())||
                u.getAuthority()==null||u.getAuthority().contains(a.getPackageName()))throw new IllegalArgumentException();
            i.setType(share.getType()).setAction(Intent.ACTION_SEND_MULTIPLE)
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM,list).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        a.startActivityForResult(i,GROUP);
    }
    void result(int request, int code, Intent i) {
        String capture=request==CAMERA?a.getSharedPreferences("camera",0).getString("pending",null):null;
        if(request==CAMERA){
            a.getSharedPreferences("camera",0).edit().remove("pending").commit();
            if(capture!=null)a.revokeUriPermission(Uri.parse(capture),3);
        }
        if (code!=Activity.RESULT_OK || (i==null&&capture==null)) { a.js("picked(null)"); return; }
        if(request==GROUP){
            String px=i.getStringExtra("px");
            if(px==null||!px.matches("PX-[0-9a-f]{16}")){a.js("picked(null)");return;}
            a.js("picked([{px:'"+px+"',name:'本机引用 · "+i.getIntExtra("count",1)+" 项'}])");return;
        }
        new Thread(()->{
            org.json.JSONArray items=new org.json.JSONArray();
            try {
                int count=request==CAMERA||i.getClipData()==null?1:i.getClipData().getItemCount();
                if(count>16)throw new IOException();
                for(int j=0;j<count;j++){
                String name="相机照片.jpg", mime="image/jpeg";
                byte[] data;
                Bitmap image=null;
                if (request==CAMERA&&capture==null) image=i.getParcelableExtra("data");
                else {
                    Uri uri=capture!=null?Uri.parse(capture):i.getClipData()==null?i.getData():i.getClipData().getItemAt(j).getUri();
                    if (uri==null || !"content".equals(uri.getScheme())) throw new IOException();
                    name="附件";
                    try (Cursor c=a.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
                        if (c!=null && c.moveToFirst() && !c.isNull(0)) name=c.getString(0);
                    }
                    String type=a.getContentResolver().getType(uri);
                    if (request==PHOTO || (type!=null && type.startsWith("image/"))) {
                        image=android.graphics.ImageDecoder.decodeBitmap(
                            android.graphics.ImageDecoder.createSource(a.getContentResolver(),uri),(decoder,info,src)->{
                                int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                                double ratio=Math.min(1.0,4096.0/Math.max(w,h));
                                ratio=Math.min(ratio,Math.sqrt(12500000.0/((double)w*h)));
                                decoder.setTargetSize(Math.max(1,(int)(w*ratio)),Math.max(1,(int)(h*ratio)));
                                decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                            });
                    } else {
                        try (InputStream f=a.getContentResolver().openInputStream(uri)) {
                            data=f.readNBytes(96*1024+1);
                        }
                        if (data.length>96*1024) throw new IOException();
                        java.nio.charset.StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(data));
                        for(byte b:data) if (b==0) throw new IOException();
                        items.put(pack(name,"text/plain",data));
                        continue;
                    }
                }
                if (image==null) throw new IOException();
                ByteArrayOutputStream buf=new ByteArrayOutputStream();
                for(int quality:new int[]{90,78,62,45}){
                    buf.reset();
                    if(image.compress(Bitmap.CompressFormat.JPEG,quality,buf)&&buf.size()<=3*1024*1024)break;
                }
                image.recycle();
                if (buf.size()==0||buf.size()>3*1024*1024) throw new IOException();
                items.put(pack(name,mime,buf.toByteArray()));

                }
                a.js("picked("+items.toString()+")");
            } catch (Exception ex) {
                for(int n=0;n<items.length();n++)draft(a,items.optJSONObject(n).optString("id")).delete();
                a.js("picked(null,'请选择图片或 96 KiB 内的 UTF-8 文本，大文件请使用本机引用')");
            }
        },"attachment").start();
    }
    static File draft(MainActivity a,String id){
        if(!id.matches("[a-f0-9-]{36}"))throw new IllegalArgumentException();
        return new File(a.getFilesDir(),"draft-"+id);
    }
    JSONObject pack(String name,String mime,byte[] bytes) throws Exception {
        String id=java.util.UUID.randomUUID().toString();
        java.nio.file.Files.write(draft(a,id).toPath(),bytes);
        JSONObject f=new JSONObject().put("name",name).put("mime",mime).put("id",id).put("size",bytes.length);
        return f;
    }
}
