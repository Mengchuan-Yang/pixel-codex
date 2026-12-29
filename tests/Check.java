package local.pixelagent.codexqa;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.webkit.WebView;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;

/** Only the separate QA variant contains this runner. No transcript is logged. */
public class Check extends Instrumentation {
    StringBuilder log=new StringBuilder();
    WebView w;
    String cwd,part;
    public void onCreate(Bundle args){
        cwd=args.getString("cwd");part=args.getString("part","smoke");start();
    }
    String js(String source) throws Exception {
        ArrayBlockingQueue<String> queue=new ArrayBlockingQueue<>(1);
        runOnMainSync(()->w.evaluateJavascript(source,v->queue.offer(String.valueOf(v))));
        return queue.poll(4,TimeUnit.SECONDS);
    }
    void check(String label,String expr,int timeout) throws Exception {
        long end=SystemClock.elapsedRealtime()+timeout;
        do {
            if("true".equals(js("!!("+expr+")"))){log.append("\nPASS "+label);return;}
            SystemClock.sleep(170);
        }while(SystemClock.elapsedRealtime()<end);
        throw new AssertionError(label+" "+js("[document.readyState,typeof state,typeof service,typeof offline==='string'?offline.slice(0,48):'',typeof calls!=='undefined'?calls.size:0]"));
    }
    void touch(long t,int action,int x,int y){
        runOnMainSync(()->{
            MotionEvent m=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,x,y,0);
            m.setSource(InputDevice.SOURCE_TOUCHSCREEN);w.dispatchTouchEvent(m);m.recycle();
        });
    }
    void swipe(int a,int b){
        long t=SystemClock.uptimeMillis();touch(t,0,480,a);
        for(int i=1;i<=22;i++){SystemClock.sleep(18);touch(t,2,480,a+(b-a)*i/22);}
        touch(t,1,480,b);SystemClock.sleep(400);
    }
    public void onStart(){
        boolean ok=false;
        try{
            MainActivity a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            w=a.page;
            check("paired TLS to Codex","window.reconnect&&service&&!connecting&&service.models.length",20000);
            check("project tree","state.projects.length>=2&&!state.projects.some(p=>p.failure)",2000);
            js("state.projects=state.projects.slice(0,2);state.pid=0;state.mode='system';go(null);toggleDeck()");
            check("expanded cards","document.querySelectorAll('.idea').length===3",800);
            js("toggleDeck();drawer();dispatchAction('preferences');settings();systemMode(true)");
            check("dark","body.dataset.mode==='dark'",800);
            js("systemMode(false);closePanel();showHub()");
            check("light / hub","body.dataset.mode==='light'&&document.querySelectorAll('.tile').length===9",800);
            js("go(null);attachments()");
            check("live skills","document.querySelectorAll('#skills .plugin').length>0",8000);
            js("hideMenu();models()");
            check("models","!!document.querySelector('[data-a=\"model:0\"]')",500);
            js("closePanel();go(null);make();$('#projectName').value='QA';$('#projectPath').value="+JSONObject.quote(cwd)+";$('#sheet form').requestSubmit()");
            check("associate existing directory","proj().name==='QA'&&proj().chats.some(c=>c.remote)&&!proj().refreshing",6000);
            js("proj().readonly=true;go(proj().chats.find(c=>c.remote&&c.title.includes('安装验收')).id)");
            check("resume CLI thread","current()?.loaded&&current().messages[0]?.a.includes('PIXEL_LINK_73')",10000);
            if("live".equals(part)){
                js("window.original=current().id;input.value='Pixel Codex Android 测试。不要调用任何工具或读取文件，只回复 PIXEL_ANDROID_07。';input.oninput();send()");
                check("turn accepted","current().running||current().messages.some(m=>m.a.includes('PIXEL_ANDROID_07'))",30000);
                js("fresh();input.value='keep my draft';input.oninput()");
                check("second chat isolation","!current().remote&&current().draft==='keep my draft'",500);
                check("reply routed to first chat","proj().chats.find(c=>c.id===original).messages.some(m=>m.a.includes('PIXEL_ANDROID_07')&&m.status==='completed')",75000);
                check("draft still intact","input.value==='keep my draft'&&!flow.innerText.includes('PIXEL_ANDROID_07')",500);
            }
            js("closePanel();go(proj().chats.filter(c=>c.remote).at(-1).id);window.initial=current().id");
            check("ready for gesture","current()?.loaded",4000);
            js("toEnd()");SystemClock.sleep(400);swipe(1440,920);
            check("pull up creates in same project","current()?.id!==initial&&proj().name==='QA'",1500);
            js("sc.scrollTop=0;window.second=current().id");SystemClock.sleep(400);swipe(680,1190);
            check("pull down to older chat","current()?.id!==second&&proj().name==='QA'",1500);
            js("input.value='saved draft';input.oninput();location.reload()");
            SystemClock.sleep(700);
            check("restart + draft persistence","window.reconnect&&service&&current()&&current().draft==='saved draft'&&input.value==='saved draft'",12000);
            js("go(proj().chats.find(c=>c.remote&&c.title.includes('安装验收')).id);input.value='remote draft';input.oninput();location.reload()");
            SystemClock.sleep(700);
            check("restart + remote history and draft","window.reconnect&&service&&current()?.loaded&&current()?.messages[0]?.a.includes('PIXEL_LINK_73')&&input.value==='remote draft'",12000);
            js("go(null);localStorage.removeItem(key)");
            ok=true;
        } catch(Throwable t){log.append("\nFAIL ").append(t.toString());}
        Bundle result=new Bundle();result.putString("stream",log.toString()+"\n");finish(ok?-1:0,result);
    }
}
