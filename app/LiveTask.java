package local.pixelagent.codex;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.provider.Settings;
import org.json.JSONObject;

/** A single user-initiated task on the status chip. No prompt, path or tool arguments. */
final class LiveTask {
    static boolean allowed(Context context){
        if(Build.VERSION.SDK_INT<36)return false;
        NotificationManager manager=context.getSystemService(NotificationManager.class);
        try{
            return manager.areNotificationsEnabled()&&Boolean.TRUE.equals(NotificationManager.class
                .getMethod("canPostPromotedNotifications").invoke(manager));
        }catch(ReflectiveOperationException|RuntimeException unsupported){return false;}
    }
    static String status(Context context){
        if(Build.VERSION.SDK_INT<36)return "需 Android 16";
        return allowed(context)?"允许显示":"普通通知";
    }
    static void settings(Activity activity){
        if(Build.VERSION.SDK_INT>=36){
            try{
                String action=(String)Settings.class.getField("ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS").get(null);
                activity.startActivity(new Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE,activity.getPackageName()));
                return;
            }catch(ReflectiveOperationException|RuntimeException unavailable){}
        }
        try{activity.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE,activity.getPackageName()));}
        catch(RuntimeException unavailable){
            android.widget.Toast.makeText(activity,"请在系统设置中检查应用通知",android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    final String key,phase,chip,detail;
    final boolean waiting;
    final int done,total;
    final long start;
    LiveTask(String id,JSONObject row){
        key=id;
        waiting="approval".equals(row.optString("status"));
        phase=waiting?"等待确认":row.optString("phase","正在处理");
        start=row.optLong("started")*1000;
        total=Math.max(0,row.optInt("total"));
        done=Math.min(total,Math.max(0,row.optInt("done")));
        int steps=row.optInt("steps");
        chip=waiting?"待确认":total>0?done+"/"+total:"执行中";
        detail=total>0?"计划完成 "+done+"/"+total+" 步":steps>0?"已记录 "+steps+" 项操作":"点按查看任务";
    }
    boolean precedes(LiveTask other){
        return other==null||(waiting!=other.waiting?waiting:start>other.start||
            (start==other.start&&key.compareTo(other.key)<0));
    }
    String signature(int count){return key+"|"+start+"|"+phase+"|"+detail+"|"+count;}
    Notification build(Context context,int count){
        Intent target=new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .setAction(context.getPackageName()+".task."+key).putExtra("dispatch",key);
        Notification.Builder b=new Notification.Builder(context,"monitor")
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle((count>1?count+" 项任务":"Pixel Codex")+" · "+phase)
            .setContentText(detail).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(PendingIntent.getActivity(context,0,target,
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
        if(start>0)b.setWhen(start).setShowWhen(true).setUsesChronometer(true);
        if(total>0)b.setProgress(total,done,false);
        // These are public SDK 36 methods. The offline Android toolchain also builds with API 35.
        if(allowed(context)){
            try{
                Notification.Builder.class.getMethod("setRequestPromotedOngoing",boolean.class).invoke(b,true);
            }catch(ReflectiveOperationException|RuntimeException unsupported){
                b.getExtras().putBoolean("android.requestPromotedOngoing",true);
            }
            try{
                Notification.Builder.class.getMethod("setShortCriticalText",String.class).invoke(b,chip);
            }catch(ReflectiveOperationException|RuntimeException unsupported){}
        }
        return b.build();
    }
}
