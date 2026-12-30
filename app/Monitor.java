package local.pixelagent.codex;

import android.app.*;
import android.content.*;
import android.os.IBinder;
import org.json.JSONObject;
import java.util.concurrent.*;

/** Separate from the WebView. Only observes application-generated dispatch IDs. */
public final class Monitor extends Service {
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
    private Link link;
    private SharedPreferences jobs;
    private NotificationManager manager;
    private volatile int latest;
    private volatile String shown="";
    private final java.util.Map<String,Integer> failures=new java.util.HashMap<>();

    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){
        link=new Link(this);
        jobs=getSharedPreferences("watch",MODE_PRIVATE);
        manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("monitor","执行中",NotificationManager.IMPORTANCE_LOW));
        manager.createNotificationChannel(new NotificationChannel("tasks","任务进度",NotificationManager.IMPORTANCE_DEFAULT));
        worker.scheduleWithFixedDelay(this::poll,1,4,TimeUnit.SECONDS);
    }
    private Notification note(String message,String key,boolean ongoing){
        Intent target=new Intent(this,MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setAction(getPackageName()+".task."+key).putExtra("dispatch",key);
        return new Notification.Builder(this,ongoing?"monitor":"tasks")
            .setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle("Pixel Codex")
            .setContentText(message).setContentIntent(PendingIntent.getActivity(this,0,target,
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
            .setOngoing(ongoing).setAutoCancel(!ongoing).setVisibility(Notification.VISIBILITY_PRIVATE).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        String nonce=intent==null?null:intent.getStringExtra("nonce");
        if(nonce!=null && nonce.matches("[0-9a-f]{32}") && !jobs.contains(nonce))
            jobs.edit().putString(nonce,"").commit();
        latest=startId;shown="";
        startForeground(171,note("正在跟踪 "+jobs.getAll().size()+" 项任务","all",true));
        return START_STICKY;
    }

    private void poll(){
        int version=latest;
        if(version==0)return;
        LiveTask selected=null;
        for(String id:jobs.getAll().keySet()){
            String status,event;
            try{
                JSONObject row=new JSONObject(link.exchange(new JSONObject().put("op","monitor").put("nonce",id).toString())).getJSONObject("data");
                status=row.getString("status");
                event=row.optString("event","");
                failures.remove(id);
                if("inProgress".equals(status)||"approval".equals(status)){
                    LiveTask current=new LiveTask(id,row);
                    if(current.precedes(selected))selected=current;
                }
            }catch(Exception ex){
                if(failures.merge(id,1,Integer::sum)<15)continue;
                failures.remove(id);
                status="unknown";event="";
            }
            String prev=jobs.getString(id,"");
            if(status.equals("absent") && prev.length()<15 && prev.matches("x*")){
                jobs.edit().putString(id,prev+"x").apply();continue;
            }
            boolean waiting=status.equals("approval");
            if(status.equals("inProgress")||status.equals("starting")){
                if("running".equals(prev))continue;
                if(!prev.isEmpty())manager.cancel(id,1);
                jobs.edit().putString(id,"running").apply();
                continue;
            }
            if(waiting && prev.equals(event))continue;
            String text=waiting?"有操作等待确认，点按查看":
                status.equals("completed")?"任务已完成":status.equals("failed")?"任务失败":
                status.equals("interrupted")?"任务已停止":"连接中断，请核对任务状态";
            manager.notify(id,1,note(text,id,false));
            if(waiting)jobs.edit().putString(id,event).commit();
            else jobs.edit().remove(id).commit();
        }
        if(version!=latest)return;
        int count=jobs.getAll().size();
        if(count==0){stopSelfResult(version);return;}
        String signature=selected==null?"pending":selected.signature(count);
        if(!signature.equals(shown)){
            Notification n=selected==null?note("正在核对任务状态","all",true):selected.build(this,count);
            if(latest==version){
                manager.notify(171,n);
                shown=signature;
            }
        }
    }
    @Override public void onDestroy(){
        worker.shutdownNow();link.close();super.onDestroy();
    }
}
