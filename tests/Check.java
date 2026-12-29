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
        throw new AssertionError(label+" "+js("[document.readyState,typeof state,typeof service,typeof offline==='string'?offline.slice(0,48):'',typeof calls!=='undefined'?calls.size:0,typeof proj==='function'?[proj().name==='QA',!!current(),!!current()?.remote,!!current()?.approval,current()?.messages?.length,input.value==='next draft',current()?.draft==='next draft']:null]"));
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
            if ("reopen".equals(part)) reopen();
            else {
                openTestThread();
                if ("preview".equals(part)) preview();
                else if ("prepare".equals(part)) prepare();
                else {
                    if ("live".equals(part)||"switch".equals(part)) live();
                    gestures();
                }
            }
            ok=true;
        } catch(Throwable t){log.append("\nFAIL ").append(t.toString());}
        Bundle result=new Bundle();result.putString("stream",log.toString()+"\n");finish(ok?-1:0,result);
    }

    void openTestThread() throws Exception {
        js("state.projects=state.projects.slice(0,2);state.pid=0;state.mode='system';go(null);toggleDeck()");
        check("expanded cards","document.querySelectorAll('.idea').length===3",800);
        js("toggleDeck();drawer();dispatchAction('preferences');settings();systemMode(true)");
        check("dark","body.dataset.mode==='dark'",800);
        js("systemMode(false);closePanel();showHub()");
        check("light / hub","body.dataset.mode==='light'&&document.querySelectorAll('.tile').length===9",800);
        js("go(null);attachments()");
        check("live skills","document.querySelectorAll('#skills .plugin').length>0",8000);
        js("hideMenu();$('#workdir').click();$('[data-a=\"workspace:1\"]').click()");
        check("project switch","proj().name==='Pixel Agent'&&$('#workdir').innerText.includes('Pixel Agent')",800);
        js("$('#pickModel').click()");
        check("models","!!document.querySelector('[data-a=\"model:0\"]')",4000);
        check("all model labels from live catalog","service.models.every((m,i)=>sheet.querySelector('[data-a=\"model:'+i+'\"]').innerText===m.label)&&sheet.querySelectorAll('[data-a^=\"model:\"]').length===service.models.length+1",1500);
        check("all live effort lists and selections","service.models.every((m,i)=>{showModels();dispatchAction('model:'+i);const buttons=[...sheet.querySelectorAll('.strengths button')];return buttons.length===m.efforts.length&&buttons.every((b,j)=>{if(b.innerText!==strengthName(m.efforts[j]))return false;dispatchAction('effort:'+j);return state.model===m.name&&state.effort===m.efforts[j]&&$('#pickModel').innerText===compactModel(m.label)&&$('#pickEffort').innerText===strengthName(m.efforts[j])})})",3500);
        js("showModels();dispatchAction('model:-1')");
        check("follow resolves to actual configuration","!state.model&&selection().model?.name===service.followModel&&$('#pickEffort').innerText===strengthName(service.followEffort)",1200);
        js("window.idx=service.models.findIndex(m=>m.efforts.includes('high')&&m.efforts.includes('max'));dispatchAction('model:'+idx);dispatchAction('effort:'+selection().model.efforts.indexOf('high'));$('#pickEffort').click()");
        check("strength menu","!!sheet.querySelector('.strengths')",3500);
        js("dispatchAction('effort:'+selection().model.efforts.indexOf('max'))");
        check("model + Max","state.model===service.models[idx].name&&$('#pickEffort').textContent==='Max'&&JSON.parse(readState()).effort==='max'",800);
        js("input.value='/model';input.oninput();$('#send').click()");
        check("local picker","!input.value&&sheet.querySelector('.strengths [aria-pressed=true]')?.textContent==='Max'&&!current()",800);
        js("dispatchAction('effort:'+selection().model.efforts.indexOf('high'));location.reload()");
        SystemClock.sleep(700);
        check("saved High on reload","window.reconnect&&service&&!connecting&&selection().model&&$('#pickEffort').textContent==='High'&&$('#pickModel').innerText===compactModel(selection().model.label)",16000);
        js("closePanel();go(null);make();$('#projectName').value='QA';$('#projectPath').value="+JSONObject.quote(cwd)+";$('#sheet form').requestSubmit()");
        check("associate existing directory","proj().name==='QA'&&proj().chats.some(c=>c.remote)&&!proj().refreshing",6000);
        js("proj().readonly=true;go(proj().chats.find(c=>c.remote&&c.title.includes('安装验收')).id)");
        check("resume CLI thread","current()?.loaded&&current().messages[0]?.a.includes('PIXEL_LINK_73')",10000);
    }

    void preview() throws Exception {
        js("fresh();systemMode(true)");
        SystemClock.sleep(450);
        int y=Integer.parseInt(js("Math.round((input.getBoundingClientRect().top+10)*devicePixelRatio)"));
        long t=SystemClock.uptimeMillis();
        touch(t,0,w.getWidth()/2,y);
        SystemClock.sleep(90);
        touch(t,1,w.getWidth()/2,y);
        check("keyboard","body.classList.contains('ime')",3800);
        check("controls fit","['#pickModel','#pickEffort','#workdir'].every(q=>$(q).scrollWidth<=$(q).clientWidth&&$(q).offsetHeight>0)&&$('#composer').getBoundingClientRect().bottom<=innerHeight-parseFloat(getComputedStyle(body).getPropertyValue('--bot'))",1200);
        SystemClock.sleep(6500);
    }

    void live() throws Exception {
        if ("switch".equals(part)){
            js("window.prev=state.model;$('#pickModel').click()");
            check("new catalog","!!sheet.querySelector('.strengths')",3500);
            js("window.other=service.models.findIndex(m=>m.name!==prev&&m.efforts.includes('medium'));dispatchAction('model:'+other);dispatchAction('effort:'+selection().model.efforts.indexOf('medium'))");
            check("different model and effort","state.model!==prev&&state.effort==='medium'&&$('#pickModel').innerText===compactModel(selection().model.label)&&$('#pickEffort').innerText==='Medium'",1200);
        } else {
            js("$('#pickEffort').click()");
            check("effort catalog","!!sheet.querySelector('.strengths')",3500);
            js("dispatchAction('effort:'+selection().model.efforts.indexOf('max'))");
        }
        js("window.original=current().id;window.before=current().messages.length;input.value='Pixel Codex Android 测试。不要调用任何工具或读取文件，只回复 PIXEL_ANDROID_07。';input.oninput();send()");
        check("turn accepted","current().running||current().messages.slice(before).some(m=>m.a.includes('PIXEL_ANDROID_07'))",30000);
        check("accepted selected model and effort","current().submitted.model===state.model&&current().submitted.effort===state.effort",2000);
        js("fresh();input.value='keep my draft';input.oninput()");
        check("second chat isolation","!current().remote&&current().draft==='keep my draft'",500);
        check("reply routed to first chat","proj().chats.find(c=>c.id===original).messages.slice(before).some(m=>m.a.includes('PIXEL_ANDROID_07')&&m.status==='completed')",75000);
        check("usage and runtime match selection","proj().chats.find(c=>c.id===original).messages.slice(before).some(m=>m.runtime?.used?.includes(state.model)&&m.runtime?.contextModel===state.model&&m.runtime?.effort===state.effort)",5000);
        check("draft still intact","input.value==='keep my draft'&&!flow.innerText.includes('PIXEL_ANDROID_07')",500);
    }

    void gestures() throws Exception {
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
        js("state.projects=state.projects.slice(0,2);state.pid=0;go(null)");
    }

    void prepare() throws Exception {
        js("proj().readonly=false;state.qaMark='PIXEL_RESTORE_CHECK_'+nonce();input.value=state.qaMark+' 进程恢复验收。只请求一次 apply_patch 在当前目录新增 pixel-recovery-check.txt，仅一行 TEST。若被拒绝就停止，不要尝试其他命令。';input.oninput();send()");
        check("awaiting scoped approval","!!current()?.approval&&current().approval.command.includes('pixel-recovery-check.txt')",50000);
        js("input.value='next draft';input.oninput()");
        check("saved follow-up","JSON.parse(readState()).projects.at(-1).chats.some(c=>c.draft==='next draft')",1000);
        SystemClock.sleep(100);
    }

    void reopen() throws Exception {
        check("persisted project + draft","proj().name==='QA'&&current()?.remote&&input.value==='next draft'",3000);
        check("task recovered","current().running&&!!current().approval",6000);
        check("prior transcript while busy","current().messages.some(m=>m.a.includes('PIXEL_LINK_73'))",4000);
        check("same approval target","current().approval.command.includes('pixel-recovery-check.txt')",1000);
        js("document.querySelector('[data-a^=\"decision:0:\"]').click()");
        check("declined once","!current().approval",6000);
        check("received final status","!current().running&&current().loaded",40000);
        check("no duplicate text or draft loss","input.value==='next draft'&&current().messages.filter(m=>m.q.includes(state.qaMark)).length===1",2000);
    }
}
