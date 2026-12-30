package local.pixelagent.codex;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.IBinder;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** Sticky workspace. Termux owns the wake lock on linked devices. */
public final class WorkspaceSession extends Service {
    private static final String CHANNEL="workspace_session";
    private static final int ID=172;
    private static volatile boolean running;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final java.util.concurrent.atomic.AtomicBoolean starting=new java.util.concurrent.atomic.AtomicBoolean();
    private static volatile long lastLaunch;
    static void ensure(Context context){
        Context c=context.getApplicationContext();
        if(!enabled(c)||!PhonePower.linked(c)||android.os.SystemClock.elapsedRealtime()-lastLaunch<3000&&lastLaunch!=0
           ||!starting.compareAndSet(false,true))return;
        worker.execute(()->{
            try{
                boolean ok=PhonePower.wake(c);
                lastLaunch=android.os.SystemClock.elapsedRealtime();
                if(enabled(c))c.getSystemService(NotificationManager.class).notify(ID,note(c,
                    ok?"已请求唤醒 Termux · 点按返回":"未能唤醒 Termux · 请核对 Root 授权"));
            }finally{starting.set(false);}
        });
    }

    private static SharedPreferences prefs(Context context){
        return context.getSharedPreferences(CHANNEL,MODE_PRIVATE);
    }
    static boolean enabled(Context context){return prefs(context).getBoolean("enabled",PhonePower.linked(context));}
    static boolean active(){return running;}

    // Started from the foreground. Removing a task does not end the session.
    static boolean set(Activity activity,boolean on){
        Intent intent=new Intent(activity,WorkspaceSession.class);
        if(!on){
            prefs(activity).edit().putBoolean("enabled",false).apply();
            activity.stopService(intent);
            Context c=activity.getApplicationContext();
            if(PhonePower.linked(c))worker.execute(()->{PhonePower.release(c);lastLaunch=0;});
            return true;
        }
        try{
            if(!running&&activity.startForegroundService(intent)==null)return false;
            prefs(activity).edit().putBoolean("enabled",true).apply();
            if(running)ensure(activity);
            return true;
        }catch(IllegalStateException|SecurityException unavailable){return false;}
    }
    @Override public IBinder onBind(Intent intent){return null;}
    private static Notification note(Context context,String text){
        int options=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open=PendingIntent.getActivity(context,ID,
            new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),options);
        return new Notification.Builder(context,CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("Pixel Codex · 后台常驻").setContentText(text)
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(!enabled(this)){
            stopSelfResult(startId);
            return START_NOT_STICKY;
        }
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"工作台常驻",NotificationManager.IMPORTANCE_LOW));
        try{
            startForeground(ID,note(this,"点按返回工作台"));
            running=true;
            ensure(this);
            return START_STICKY;
        }catch(IllegalStateException|SecurityException unavailable){
            prefs(this).edit().putBoolean("enabled",false).apply();
            stopSelfResult(startId);
            return START_NOT_STICKY;
        }
    }
    @Override public void onDestroy(){
        running=false;
        super.onDestroy();
    }
}
