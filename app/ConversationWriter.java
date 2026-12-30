package local.pixelagent.codex;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.net.Uri;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * A single explicit export, chunked across the trusted WebView bridge.
 * The provider publishes it only after a successful flush and close.
 */
final class ConversationWriter {
    private final ContentResolver resolver;
    private String session;
    private Uri uri;
    private Writer stream;
    private boolean closed;
    ConversationWriter(MainActivity host){resolver=host.getContentResolver();}
    private boolean owns(String id){return session!=null&&session.equals(id);}
    @JavascriptInterface public synchronized String begin(String id){
        if(closed||session!=null||id==null||!id.matches("[0-9a-f]{32}"))return "";
        String date=new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date());
        String name="PixelCodex-"+date+"-"+id.substring(0,6)+".md";
        try{
            session=id;
            ContentValues values=new ContentValues();
            values.put("_display_name",name);
            values.put("mime_type","text/markdown");
            values.put("is_pending",1);
            uri=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
            if(uri==null)throw new IOException();
            stream=new BufferedWriter(new OutputStreamWriter(resolver.openOutputStream(uri),StandardCharsets.UTF_8));
            return name;
        }catch(Exception unavailable){abort();return "";}
    }
    @JavascriptInterface public synchronized boolean append(String id,String data){
        if(!owns(id))return false;
        try{
            if(data==null||data.length()>65536)throw new IOException();
            stream.write(data);
            return true;
        }catch(Exception failed){abort();return false;}
    }
    @JavascriptInterface public synchronized boolean finish(String id){
        if(!owns(id))return false;
        try{
            stream.close();stream=null;
            ContentValues values=new ContentValues();values.put("is_pending",0);
            if(resolver.update(uri,values,null,null)!=1)throw new IOException();
            uri=null;session=null;
            return true;
        }catch(Exception failed){abort();return false;}
    }
    @JavascriptInterface public synchronized void cancel(String id){if(owns(id))abort();}
    synchronized void reset(){abort();}
    synchronized void close(){closed=true;abort();}
    private void abort(){
        if(stream!=null)try{stream.close();}catch(Exception ignored){}
        if(uri!=null)try{resolver.delete(uri,null,null);}catch(Exception ignored){}
        session=null;stream=null;uri=null;
    }
}
