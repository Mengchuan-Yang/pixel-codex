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
        String stream=u.getQueryParameter("stream");
        if(stream!=null){
            try{return VideoPipe.descriptor(getContext(),stream);}
            catch(IOException e){throw new FileNotFoundException("Video closed");}
        }
        return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}

    private static String clock(int millis){
        int s=Math.max(0,millis)/1000;
        return String.format(java.util.Locale.ROOT,"%d:%02d",s/60,s%60);
    }
    private static void audio(MainActivity a,Uri uri,String name){
        android.media.MediaPlayer player=new android.media.MediaPlayer();
        android.widget.LinearLayout row=new android.widget.LinearLayout(a);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.SeekBar track=new android.widget.SeekBar(a);
        track.setContentDescription("播放进度");
        android.widget.TextView time=new android.widget.TextView(a);
        row.addView(track,new android.widget.LinearLayout.LayoutParams(0,-2,1));row.addView(time);
        AppSheet sheet=new AppSheet(a,name,row,0);
        android.widget.Button toggle=sheet.action("播放",true,()->{
            if(player.isPlaying())player.pause();else player.start();
        });
        sheet.action("关闭",false,sheet::dismiss);
        track.setEnabled(false);toggle.setEnabled(false);
        sheet.onTheme=()->{
            time.setTextColor(a.colors[3]);
            android.content.res.ColorStateList accent=android.content.res.ColorStateList.valueOf(a.colors[4]);
            track.setThumbTintList(accent);track.setProgressTintList(accent);
        };
        Runnable tick=new Runnable(){
            public void run(){
                if(!sheet.isShowing())return;
                int pos=player.getCurrentPosition();
                time.setText(clock(pos)+" / "+clock(player.getDuration()));
                if(!track.isPressed())track.setProgress(pos);
                toggle.setText(player.isPlaying()?"暂停":"播放");
                track.postDelayed(this,250);
            }
        };
        sheet.onClose=()->{track.removeCallbacks(tick);player.release();};
        player.setOnPreparedListener(p->{
            if(!sheet.isShowing())return;
            track.setMax(p.getDuration());track.setEnabled(true);toggle.setEnabled(true);
            p.start();tick.run();
        });
        track.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(android.widget.SeekBar b,int pos,boolean user){if(user)player.seekTo(pos);}
            public void onStartTrackingTouch(android.widget.SeekBar b){}
            public void onStopTrackingTouch(android.widget.SeekBar b){}
        });
        Runnable failed=()->{
            toggle.setEnabled(false);track.setEnabled(false);sheet.dismiss();
            a.js("toast('无法播放该音频，请用其他应用打开')");
        };
        player.setOnErrorListener((p,what,extra)->{failed.run();return true;});
        sheet.show();
        try{player.setDataSource(a,uri);player.prepareAsync();}
        catch(IOException|RuntimeException e){failed.run();}
    }
    private static void play(MainActivity a,Uri uri,String name){
        if(name.matches("(?i).*\\.(wav|m4a|mp3|ogg|opus|aac|flac)$")){audio(a,uri,name);return;}
        playVideo(a,uri,name,()->{});
    }
    static void playVideo(MainActivity a,Uri uri,String name,Runnable release){
        android.widget.VideoView video=new android.widget.VideoView(a);
        android.widget.MediaController controls=new android.widget.MediaController(a);
        video.setMediaController(controls);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(a);
        frame.addView(video,new android.widget.FrameLayout.LayoutParams(-1,-1,android.view.Gravity.CENTER));
        AppSheet dialog=new AppSheet(a,name,frame,80);
        dialog.action("关闭",false,dialog::dismiss);
        dialog.onClose=()->{release.run();video.stopPlayback();};
        video.setOnErrorListener((player,what,extra)->{
            dialog.dismiss();a.js("toast('系统解码失败，请选择其他应用打开')");return true;
        });
        dialog.show();
        video.setVideoURI(uri);video.start();
    }
    static void open(MainActivity a,Link link,String cwd,String path,String action){
        if("playOut".equals(action)&&path.matches("(?i).*\\.(mp4|webm|m4v|mov)$")){
            VideoPipe.open(a,link,cwd,path);return;
        }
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
                    if("chromeOut".equals(action)&&name.matches("(?i).*\\.html?")){
                        HtmlPreview.openBrowser(a,uri);return;
                    }
                    if("imageOut".equals(action)&&name.matches("(?i).*\\.(png|jpe?g|gif|webp|avif|bmp|heic|heif)")){
                        Viewer.image(a,local,name);return;
                    }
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
