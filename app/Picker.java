package local.pixelagent.codex;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.speech.RecognizerIntent;
import android.util.Base64;
import java.io.*;
import java.util.ArrayList;
import org.json.JSONObject;

final class Picker {
    static final int VOICE=21, CAMERA=22, PHOTO=23, FILE=24;
    final MainActivity a;
    Picker(MainActivity a) { this.a=a; }

    void open(String kind) {
        try {
            if (kind.equals("voice")) {
                a.startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM), VOICE);
            } else if (kind.equals("camera")) {
                a.startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE), CAMERA);
            } else {
                boolean photo = kind.equals("photos");
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(photo?"image/*":"*/*");
                a.startActivityForResult(i, photo?PHOTO:FILE);
            }
        } catch (RuntimeException ex) {
            a.js("picked(null,'未找到可用的系统应用')");
        }
    }

    void result(int request, int code, Intent i) {
        if (code!=Activity.RESULT_OK || i==null) { a.js("picked(null)"); return; }
        if (request==VOICE) {
            ArrayList<String> text=i.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (text!=null && !text.isEmpty()) a.js("picked({voice:"+JSONObject.quote(text.get(0))+"})");
            else a.js("picked(null)");
            return;
        }
        new Thread(()->{
            try {
                String name="相机预览.jpg", mime="image/jpeg";
                byte[] data;
                Bitmap image=null;
                if (request==CAMERA) image=i.getParcelableExtra("data");
                else {
                    Uri uri=i.getData();
                    if (uri==null || !"content".equals(uri.getScheme())) throw new IOException();
                    name="附件";
                    try (Cursor c=a.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
                        if (c!=null && c.moveToFirst() && !c.isNull(0)) name=c.getString(0);
                    }
                    String type=a.getContentResolver().getType(uri);
                    if (request==PHOTO || (type!=null && type.startsWith("image/"))) {
                        BitmapFactory.Options opts=new BitmapFactory.Options();
                        opts.inJustDecodeBounds=true;
                        try (InputStream f=a.getContentResolver().openInputStream(uri)) {
                            BitmapFactory.decodeStream(f,null,opts);
                        }
                        if (opts.outWidth<=0 || opts.outHeight<=0) throw new IOException();
                        opts.inJustDecodeBounds=false;
                        opts.inSampleSize=1;
                        while (Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>2048) opts.inSampleSize*=2;
                        try (InputStream f=a.getContentResolver().openInputStream(uri)) {
                            image=BitmapFactory.decodeStream(f,null,opts);
                        }
                    } else {
                        try (InputStream f=a.getContentResolver().openInputStream(uri)) {
                            data=f.readNBytes(96*1024+1);
                        }
                        if (data.length>96*1024) throw new IOException();
                        java.nio.charset.StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(data));
                        for(byte b:data) if (b==0) throw new IOException();
                        publish(name,"text/plain",data);
                        return;
                    }
                }
                if (image==null) throw new IOException();
                ByteArrayOutputStream buf=new ByteArrayOutputStream();
                image.compress(Bitmap.CompressFormat.JPEG,88,buf);
                image.recycle();
                if (buf.size()>3*1024*1024) throw new IOException();
                publish(name,mime,buf.toByteArray());
            } catch (Exception ex) {
                a.js("picked(null,'请选择可读取的图片或 96 KiB 以内的 UTF-8 文本')");
            }
        },"attachment").start();
    }
    void publish(String name,String mime,byte[] bytes) throws Exception {
        JSONObject f=new JSONObject().put("name",name).put("mime",mime)
            .put("data",Base64.encodeToString(bytes,Base64.NO_WRAP));
        a.js("picked("+f.toString()+")");
    }
}
