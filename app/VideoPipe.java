package local.pixelagent.codex;

import android.net.Uri;
import android.os.*;
import android.os.storage.StorageManager;
import android.system.ErrnoException;
import android.system.OsConstants;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.net.ssl.SSLSocket;
import org.json.JSONObject;

/** One read-only, seekable video, tied to the lifetime of the player dialog. */
final class VideoPipe extends ProxyFileDescriptorCallback {
    private static final ConcurrentHashMap<String,VideoPipe> streams=new ConcurrentHashMap<>();
    private final String id=UUID.randomUUID().toString();
    private final HandlerThread worker=new HandlerThread("video-ranges");
    private final byte[] buffer=new byte[1024*1024];
    private long size,start=-1;
    private int count;
    private DataInputStream in;
    private DataOutputStream out;
    private volatile SSLSocket socket;
    private volatile boolean closed;
    private Handler handler;

    static ParcelFileDescriptor descriptor(android.content.Context ctx,String id)throws IOException{
        VideoPipe stream=streams.get(id);
        if(stream==null||stream.closed)throw new FileNotFoundException();
        return ctx.getSystemService(StorageManager.class).openProxyFileDescriptor(
            ParcelFileDescriptor.MODE_READ_ONLY,stream,stream.handler);
    }
    // The player may reopen a descriptor. The dialog owns the connection.
    @Override public void onRelease(){}
    @Override public long onGetSize(){return size;}
    @Override public int onRead(long pos,int length,byte[] dst)throws ErrnoException{
        if(pos>=size)return 0;
        if(pos<0||closed)throw new ErrnoException("video",OsConstants.EIO);
        try{
            if(start<0||pos<start||pos+Math.min(length,size-pos)>start+count){
                int next=(int)Math.min(buffer.length,size-pos);
                out.writeLong(pos);out.writeInt(next);out.flush();
                in.readFully(buffer,0,next);
                start=pos;count=next;
            }
            int offset=(int)(pos-start);
            int n=Math.min(length,count-offset);
            System.arraycopy(buffer,offset,dst,0,n);
            return n;
        }catch(IOException ex){throw new ErrnoException("video",OsConstants.EIO);}
    }
    private void close(){
        if(closed)return;
        closed=true;streams.remove(id);
        worker.quitSafely();
        SSLSocket active=socket;
        if(active!=null)new Thread(()->{
            try{active.close();}catch(IOException ignored){}
        },"video-close").start();
    }
    private void connect(Link link,String cwd,JSONObject info)throws Exception{
        JSONObject req=new JSONObject().put("op","video").put("cwd",cwd)
            .put("path",info.getString("path")).put("stamp",info.getString("stamp"));
        SSLSocket conn=link.connect(req.toString());
        socket=conn;
        if(closed){conn.close();throw new InterruptedIOException();}
        in=new DataInputStream(conn.getInputStream());
        out=new DataOutputStream(new BufferedOutputStream(conn.getOutputStream()));
        size=in.readLong();
        if(size<=0||size!=info.getLong("size"))throw new IOException();
    }
    static void open(MainActivity a,Link link,String cwd,String path){
        VideoPipe stream=new VideoPipe();
        AppSheet loading=new AppSheet(a,"正在打开视频",null,0);
        loading.setMessage(path.substring(path.lastIndexOf('/')+1));
        loading.action("取消",false,loading::dismiss);
        loading.onClose=stream::close;
        loading.show();
        new Thread(()->{
            try{
                JSONObject req=new JSONObject().put("op","output").put("cwd",cwd).put("path",path);
                JSONObject row=new JSONObject(link.exchange(req.toString())).getJSONObject("data");
                String name=row.getString("name");
                long size=row.getLong("size");
                if(size<=0)throw new IOException();
                boolean shared=row.getString("path").startsWith("/storage/emulated/0/");
                if(shared&&size>536870912L){
                    fail(a,loading,"视频超过 512 MiB，请用系统播放器直接打开原文件");return;
                }
                a.runOnUiThread(()->loading.setMessage(name+"\n正在准备只读预览 · "+((size+1048575)/1048576)+" MiB"));
                if(stream.closed)return;
                stream.connect(link,cwd,row);
                a.runOnUiThread(()->{
                    if(a.isDestroyed()||a.isFinishing()||!loading.isShowing()||a.sheet!=loading){
                        loading.dismiss();stream.close();return;
                    }
                    loading.onClose=null;loading.dismiss();
                    stream.worker.start();
                    stream.handler=new Handler(stream.worker.getLooper());
                    streams.put(stream.id,stream);
                    Uri uri=new Uri.Builder().scheme("content").authority(a.getPackageName()+".outputs")
                        .appendPath(stream.id+".mp4").appendQueryParameter("stream",stream.id).build();
                    try{Outputs.playVideo(a,uri,name,stream::close);}
                    catch(RuntimeException e){stream.close();a.js("toast('播放器未能启动，请重试')");}
                });
            }catch(Exception e){
                stream.close();
                fail(a,loading,"无法读取视频，请核对路径、文件是否已变动和剩余空间");
            }
        },"prepare-video").start();
    }
    private static void fail(MainActivity a,AppSheet loading,String message){
        a.runOnUiThread(()->{
            if(!loading.isShowing())return;
            loading.dismiss();a.js("toast("+JSONObject.quote(message)+")");
        });
    }
}
