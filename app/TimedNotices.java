package local.pixelagent.codex;
import android.app.*;
import android.app.job.*;
import android.content.*;
import org.json.*;

/** Android defers this notification check during Doze. Termux owns execution. */
public class TimedNotices extends JobService {
    static void register(Context ctx){
        JobScheduler scheduler=ctx.getSystemService(JobScheduler.class);
        if(scheduler.getPendingJob(270)==null)scheduler.schedule(new JobInfo.Builder(270,
            new ComponentName(ctx,TimedNotices.class)).setPeriodic(900000).build());
    }
    @Override public boolean onStartJob(JobParameters params){
        new Thread(()->{
            Link link=new Link(this);
            try{
                JSONArray results=new JSONObject(link.exchange("{\"op\":\"timedResults\"}")).getJSONArray("data");
                NotificationManager mgr=getSystemService(NotificationManager.class);
                mgr.createNotificationChannel(new NotificationChannel("tasks","任务进度",NotificationManager.IMPORTANCE_DEFAULT));
                SharedPreferences seen=getSharedPreferences("timed",MODE_PRIVATE);
                for(int j=0;j<results.length();j++){
                    JSONObject row=results.getJSONObject(j);
                    String key=row.getString("id");
                    if(seen.contains(key)||!mgr.areNotificationsEnabled())continue;
                    Intent target=new Intent(this,MainActivity.class).setAction(getPackageName()+".task."+key).putExtra("dispatch",key);
                    mgr.notify(key,2,new Notification.Builder(this,"tasks").setSmallIcon(android.R.drawable.stat_notify_chat)
                      .setContentTitle("Pixel Codex").setContentText("completed".equals(row.getString("status"))?"定时任务完成":"定时任务需要核对")
                      .setContentIntent(PendingIntent.getActivity(this,0,target,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
                      .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());
                    seen.edit().putBoolean(key,true).apply();
                }
            }catch(Exception ignored){}finally{link.close();jobFinished(params,false);}
        },"timed-notification").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p){return false;}
}
