package local.pixelagent.codex;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.IBinder;

/** Opt-in session with a visible return shortcut. No wake lock, timer or RPC. */
public final class WorkspaceSession extends Service {
    private static final String CHANNEL="workspace_session", STOP="stop-session";
    private static final int ID=172;
    private static volatile boolean running;

    private static SharedPreferences prefs(Context context){
        return context.getSharedPreferences(CHANNEL,MODE_PRIVATE);
    }
    static boolean enabled(Context context){return prefs(context).getBoolean("enabled",false);}
    static boolean active(){return running;}

    // Only invoked from a visible activity. Removing the task ends this
    // session. The preference is applied again on the next explicit launch.
    static boolean set(Activity activity,boolean on){
        Intent intent=new Intent(activity,WorkspaceSession.class);
        if(!on){
            prefs(activity).edit().putBoolean("enabled",false).apply();
            activity.stopService(intent);
            return true;
        }
        try{
            if(!running&&activity.startForegroundService(intent)==null)return false;
            prefs(activity).edit().putBoolean("enabled",true).apply();
            return true;
        }catch(IllegalStateException|SecurityException unavailable){return false;}
    }
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&STOP.equals(intent.getAction())){
            prefs(this).edit().putBoolean("enabled",false).apply();
        }
        if(!enabled(this)){
            stopSelfResult(startId);
            return START_NOT_STICKY;
        }
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"工作台常驻",NotificationManager.IMPORTANCE_LOW));
        int options=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open=PendingIntent.getActivity(this,ID,
            new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),options);
        PendingIntent stop=PendingIntent.getService(this,ID,
            new Intent(this,WorkspaceSession.class).setAction(STOP),options);
        Notification note=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("Pixel Codex · 后台常驻").setContentText("点按返回工作台")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(new Notification.Action.Builder(null,"关闭常驻",stop).build()).build();
        try{
            startForeground(ID,note);
            running=true;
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
