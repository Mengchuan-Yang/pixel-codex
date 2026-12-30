package local.pixelagent.codexqa200;

import android.app.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.JSONObject;
import java.util.concurrent.*;

final class LifecycleChecks {
    private final Experience x;
    private final Check t;
    private final MainActivity host;
    LifecycleChecks(Experience x){this.x=x;t=x.t;host=x.host;}

    private Bitmap frame()throws Exception{
        Bitmap b=Bitmap.createBitmap(120,240,Bitmap.Config.ARGB_8888);
        ArrayBlockingQueue<Integer> done=new ArrayBlockingQueue<>(1);
        t.runOnMainSync(()->{
            int[] xy=new int[2]; t.w.getLocationInWindow(xy);
            PixelCopy.request(host.getWindow(),new Rect(xy[0],xy[1],xy[0]+t.w.getWidth(),xy[1]+t.w.getHeight()),
                b,done::offer,new Handler(Looper.getMainLooper()));
        });
        if(!Integer.valueOf(PixelCopy.SUCCESS).equals(done.poll(2,TimeUnit.SECONDS)))throw new AssertionError("capture");
        return b;
    }
    private float delta(Bitmap a,Bitmap b){
        long total=0;
        for(int i=5;i<115;i++)for(int j=40;j<230;j++){
            int p=a.getPixel(i,j),q=b.getPixel(i,j);
            total+=Math.abs(Color.red(p)-Color.red(q))+Math.abs(Color.green(p)-Color.green(q))+Math.abs(Color.blue(p)-Color.blue(q));
        }
        return total/(3f*110*190);
    }
    void cold()throws Exception{
        t.js("state.skin='glass';state.reduceGlass=state.reduceMotion=false;theme();go(42);input.blur()");
        x.waitMs(450);
        Bitmap chat=frame();
        // Stress the actual cross-compositor interval. Keep the final DOM on screen
        // for many frames before allowing native animation to start.
        PanelMotion.qaDelay=true;
        t.tapControl("header [data-a=more]");
        x.ok("first open armed","nativePanel?.active&&document.documentElement.classList.contains('nativePanel')");
        x.waitMs(110);
        Bitmap gap=frame();
        if(host.panelMotion.position()<t.w.getHeight()*.47f)throw new AssertionError("entry already started");
        x.waitMs(1050);
        Bitmap opened=frame();
        float before=delta(chat,gap),after=delta(chat,opened);
        t.log.append("\nfirst frame mean error "+before+" final difference "+after);
        if(before>=Math.max(1,after*.1)||after<4)throw new AssertionError("open sheet leaked into first frame");
        t.log.append("\nPASS cold gate matches the chat before the first animation frame");
        x.ok("final menu","$('#sheetTitle').textContent==='更多'&&nativePanel?.active");
        t.js("closePanel()");
    }
    private static volatile JSONObject dispatch;
    static String monitor(Link link,String request)throws Exception{
        JSONObject row=dispatch;
        if(row!=null&&"ab".repeat(16).equals(new JSONObject(request).optString("nonce")))
            return new JSONObject().put("ok",true).put("data",row).toString();
        return link.exchange(request);
    }

    void live()throws Exception{
        NotificationManager nm=host.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("monitor","执行中",NotificationManager.IMPORTANCE_LOW));
        String id="ab".repeat(16);
        JSONObject row=new JSONObject().put("phase","执行命令").put("status","inProgress")
            .put("started",System.currentTimeMillis()/1000-61).put("done",2).put("total",5);
        LiveTask task=new LiveTask(id,row);
        LiveTask approval=new LiveTask("cd".repeat(16),row.put("status","approval"));
        if(!approval.precedes(task)||!"待确认".equals(approval.chip)||!"2/5".equals(task.chip))
            throw new AssertionError("wrong priority or counter");
        Notification n=task.build(host,1);
        if(n.extras.getInt(Notification.EXTRA_PROGRESS)!=2||n.extras.getInt(Notification.EXTRA_PROGRESS_MAX)!=5||
           !n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)||n.contentIntent==null)
            throw new AssertionError("task notification");
        t.log.append("\nPASS task count, waiting priority, elapsed time and deep link");
        if(Build.VERSION.SDK_INT<36||!nm.areNotificationsEnabled())return;
        boolean eligible=(Boolean)Notification.class.getMethod("hasPromotableCharacteristics").invoke(n);
        int flag=Notification.class.getField("FLAG_PROMOTED_ONGOING").getInt(null);
        t.log.append("\nlive allowed="+LiveTask.allowed(host)+" eligible="+eligible);
        try{
            nm.notify(818,n);
            x.waitMs(1400);
            boolean found=false;
            for(android.service.notification.StatusBarNotification s:nm.getActiveNotifications()){
                if(s.getId()!=818)continue;
                found=true;
                t.log.append(" promoted="+((s.getNotification().flags&flag)!=0));
            }
            if(!found||!eligible)throw new AssertionError("system registration");
            t.log.append("\nPASS posted and read back the live task");
        }finally{nm.cancel(818);}
        dispatch=row.put("status","inProgress");
        try{
            t.runOnMainSync(()->host.startForegroundService(new android.content.Intent(host,Monitor.class).putExtra("nonce",id)));
            x.waitMs(2500);
            boolean live=false;
            for(android.service.notification.StatusBarNotification s:nm.getActiveNotifications()){
                if(s.getId()!=171)continue;
                Notification active=s.getNotification();
                live=active.extras.getInt(Notification.EXTRA_PROGRESS)==2
                    &&(active.flags&Notification.FLAG_FOREGROUND_SERVICE)!=0;
                t.log.append("\nforeground promoted="+((active.flags&flag)!=0));
            }
            if(!live)throw new AssertionError("foreground task missing");
            dispatch=new JSONObject().put("status","completed");
            x.waitMs(4200);
            boolean done=false;
            for(android.service.notification.StatusBarNotification s:nm.getActiveNotifications()){
                if(s.getId()==171)throw new AssertionError("finished task still active");
                if(id.equals(s.getTag()))done=true;
            }
            if(!done)throw new AssertionError("completion missing");
            t.log.append("\nPASS real foreground service updates and removes live activity on completion");
        }finally{
            dispatch=null;nm.cancel(id,1);
            host.stopService(new android.content.Intent(host,Monitor.class));
            host.getSharedPreferences("watch",0).edit().remove(id).commit();
        }
    }

    private Button button(View v,String text){
        if(v instanceof Button&&text.contentEquals(((Button)v).getText()))return (Button)v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){Button b=button(g.getChildAt(i),text);if(b!=null)return b;}
        }
        return null;
    }
    private void press(String label){
        t.runOnMainSync(()->{
            if(host.sheet==null)throw new AssertionError("no sheet");
            Button b=button(host.sheet.getWindow().getDecorView(),label);
            if(b==null||!b.performClick())throw new AssertionError(label);
        });
    }
    static final class Fake implements Shutdown.Backend {
        volatile int active,stops,saves,reserves,cancels;
        public JSONObject call(String action)throws Exception{
            if(action.equals("save"))saves++;
            if(action.equals("cancel"))cancels++;
            if(action.equals("reserve"))reserves++;
            return new JSONObject().put("active",active).put("ready",active==0).put("waiting",saves);
        }
        public boolean stop(){stops++;return false;}
    }
    void power()throws Exception{
        Fake f=new Fake();
        t.runOnMainSync(()->host.shutdown=new Shutdown(host,f));
        t.js("showHub()");
        x.ok("power control on More tab","state.hub&&$('#powerExit').offsetHeight>0");
        t.js("$('#powerExit').click()");
        x.waitMs(200);
        if(f.stops+f.reserves!=0)throw new AssertionError("synthetic click");
        x.tap("#powerExit");
        x.ok("exit reset after test double","!window.powerBusy");
        if(f.stops!=1||f.reserves!=1||host.sheet!=null)throw new AssertionError("idle exit "+f.stops+" "+f.reserves);
        t.log.append("\nPASS idle exits without a dialog, synthetic click ignored");
        f.active=2;
        x.tap("#powerExit");
        press("取消");
        x.waitMs(200);
        if(f.stops!=1||f.saves!=0)throw new AssertionError("cancel");
        t.log.append("\nPASS cancellation keeps both tasks");
        x.tap("#powerExit");
        press("保存断点并退出");
        x.waitMs(550);
        if(f.stops!=1||f.saves!=1)throw new AssertionError("early shutdown");
        f.active=0;
        x.waitMs(1900);
        if(f.stops!=2||f.saves!=1||f.reserves!=2)throw new AssertionError("missing final reserve");
        t.log.append("\nPASS wait for all saved checkpoints and recheck before shutdown");
        t.js("qa280.c.draft='保留本地草稿';rpc=async()=>({messages:qa280.c.messages});service.resumePoints=[{remote:'demo',cwd:proj().cwd,note:'阶段一完成，下一步验证界面',turn:'b',saved:42}];toolGrid()");
        x.ok("checkpoint card","$('.resumePoints')?.textContent.includes('验证界面')");
        x.tap("[data-resume]");
        x.ok("restores same thread with local draft intact","current()===qa280.c&&input.value==='保留本地草稿'");
        t.js("qa280.c.draft='';showHub()");
        x.tap("[data-resume]");
        x.ok("resuming prepares an unsent draft","current()===qa280.c&&input.value.startsWith('请从上次保存的断点继续')&&!current().pending");
    }
}
