package local.pixelagent.codexqa200;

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
            if ("offline".equals(part)){
                check("offline at launch","window.reconnect&&!connecting&&!service&&!$('#connection').hidden",7000);
                js("go(null);input.value='离线草稿🔍';input.oninput();save()");
                check("draft saved offline","JSON.parse(readState()).projects[state.pid].homeDraft===input.value",1000);
                check("auto reconnect with original draft","service&&!connecting&&$('#connection').hidden&&input.value==='离线草稿🔍'&&!current()",33000);
                js("input.value='';input.oninput();save()");
            }
            check("paired TLS to Codex","window.reconnect&&service&&!connecting&&service.models.length",20000);
            check("project tree","state.projects.length>=2&&!state.projects.some(p=>p.failure)",2000);
            if ("offline".equals(part)) check("permissions reloaded","service.fullAccess===true",1000);
            else if ("batch".equals(part)) batchTitles();
            else if ("pan".equals(part)) panTitles();
            else if ("panel".equals(part)) panelTest();
            else if ("restore202".equals(part)) restore202();
            else if ("ideas".equals(part)) suggestions();
            else if ("reopen".equals(part)) reopen();
            else {
                openTestThread();
                if ("start202".equals(part)) start202();
                else if ("folders".equals(part)) createFolderTest();
                else if ("modes".equals(part)) modes();
                else if ("permissions".equals(part)) permissionMenu();
                else if ("stress".equals(part)) stress();
                else if ("reference".equals(part)) referenceTest();
                else if ("flow".equals(part)) flowTest();
                else if ("workbench".equals(part)) workbench();
                else if ("titles".equals(part)) titles();
                else if ("names".equals(part)) names();
                else if ("preview".equals(part)) preview();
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

    void tapControl(String selector)throws Exception{
        String box="$("+JSONObject.quote(selector)+").getBoundingClientRect()";
        int x=Integer.parseInt(js("Math.round(("+box+".left+"+box+".width/2)*devicePixelRatio)"));
        int y=Integer.parseInt(js("Math.round(("+box+".top+"+box+".height/2)*devicePixelRatio)"));
        long t=SystemClock.uptimeMillis();
        touch(t,0,x,y);SystemClock.sleep(70);touch(t,1,x,y);
    }
    void permissionMenu()throws Exception{
        js("go(create().id);setPermission('full');state.mode='dark';theme();input.value='测试草稿';input.oninput()");
        tapControl("#input");
        check("keyboard visible","body.classList.contains('ime')",4200);
        SystemClock.sleep(420);
        tapControl("#permission");
        check("five permission options anchored","document.querySelectorAll('#permissions button').length===5&&$('#permissions .perm-full').ariaChecked==='true'&&$('#permissions').getBoundingClientRect().top>=0&&$('#permissions').getBoundingClientRect().bottom<=$('#permission').getBoundingClientRect().top",3000);
        SystemClock.sleep(550);
        log.append("\nIME held "+js("body.classList.contains('ime')"));
        capturePanel(203);
        tapControl("#permissions .perm-auto");
        check("auto selected","!body.classList.contains('attaching')&&permissionMode(proj(),current())==='auto'&&input.value==='测试草稿'",1500);
        js("location.reload()");SystemClock.sleep(900);
        check("preference and draft survived","window.reconnect&&service&&!connecting&&permissionMode(proj(),current())==='auto'&&input.value==='测试草稿'",18000);
        js("$('#permission').click();navigateBack()");
        check("back dismisses permissions","!body.classList.contains('attaching')&&permissionMode(proj(),current())==='auto'",1200);
        js("current().plan=true;syncComposer();$('#permission').click();dispatchAction('permit:3')");
        check("plan stays read-only","permissionMode(proj(),current())==='read'&&!fullAccess(proj(),current())",1000);
    }
    void modes()throws Exception{
        js("go(create().id);state.model=null;state.effort=null;syncSelection()");
        String[] names={"default","auto","read","full","custom"};
        for(int i:new int[]{3,1,2,0,4}){
            js("$('#permission').click();dispatchAction('permit:"+i+"');input.value='权限验收 "+i+"，只回复 OK，不要调用任何工具。';input.oninput();$('#send').click()");
            check("dispatch "+names[i],"!current().sending&&(current().running||current().readError)",35000);
            log.append("\nState "+names[i]+" "+js("[current().submitted?.mode,current().submitted?.approval,current().submitted?.reviewer, current().readError?.includes('未确认')]"));
            check("mode acknowledged "+names[i],"current().running&&current().submitted.reviewer==='"+(i==1?"auto_review":"user")+"'",1600);
            check("completed "+names[i],"!current().running&&current().loaded&&current().messages.at(-1).status==='completed'",60000);
        }
        check("five turns same thread","current().messages.length===5",3000);
    }

    void stress() throws Exception {
        js("closePanel();drawer()");
        if("true".equals(js("!!service.profile?.avatar&&!!service.profile?.username")))
            check("cached username and avatar rendered","$('.identity img')?.naturalWidth>0&&$('.identity small').textContent==='@'+service.profile.username",2000);
        js("closePanel();window.ids=proj().chats.filter(c=>c.remote).slice(0,3).map(c=>c.id);for(let i=0;i<30;i++)go(ids[i%ids.length]);go(ids[0])");
        check("30 switches finish on correct thread","ids.length>=2&&current()?.id===ids[0]&&current().loaded&&current().messages.length&&!proj().chats.some(c=>c.loading)",18000);
        js("go(create().id);dispatchAction('permit:0');closePanel();input.value='中文🧪'.repeat(4000);input.oninput();choice={owner:current()};picked({sharedText:'分享末尾'});addFiles(current(),Array.from({length:16},(_,i)=>({px:'PX-'+String(i).padStart(16,'0'),name:'测试'+i})));addFiles(current(),[{px:'PX-0000000000000016',name:'extra'}]);closePanel();save();location.reload()");
        SystemClock.sleep(800);
        check("long draft, shared text, 16 references persist and 17th blocked","window.reconnect&&service&&!connecting&&input.value==='中文🧪'.repeat(4000)+'分享末尾'&&current()?.files?.length===16&&current().files[15].name==='测试15'",18000);
        check("workspace persisted through reload","proj().restricted&&!proj().readonly&&!fullAccess(proj(),current())",1200);
        js("delete current().files;dispatchAction('permit:3');closePanel();current().plan=true;syncSelection()");
        check("Plan stays locked","!fullAccess(proj(),current())&&!$('#permission').classList.contains('fullAccess')",1000);
        js("current().plan=false;state.model=null;state.effort=null;syncSelection();input.value='隔离测试，只执行 sleep 5 然后回复 DONE。';input.oninput();$('#send').click()");
        check("accepted real unrestricted task","current().running&&current().submitted.approval==='never'&&$('#send').dataset.a==='stop'&&!$('#send').disabled",30000);
        js("input.value='仅回复 QUEUE_GUARD';input.oninput();dispatchAction('enqueue');dispatchAction('permit:2');closePanel()");
        check("permission downgraded during run","proj().readonly&&current().queue[0].full",1000);
        check("turn completed","!current().running&&current().loaded&&current().messages.at(-1).status==='completed'",60000);
        SystemClock.sleep(1800);
        check("queued full access task paused","!current().sending&&!current().pending&&current().queue.length===1&&current().messages.length===1&&!current().running",1500);
        js("dispatchAction('cancelQueue:0');closePanel();input.value='验收停止功能。只运行 sleep 15，结束后回复 DONE';input.oninput();$('#send').click()");
        check("running second task","current().running&&current().submitted.mode==='read-only'&&current().messages.at(-1).steps.length>0",35000);
        js("$('#send').click()");
        check("interrupted by stop button","!current().running&&current().loaded&&current().messages.at(-1).status==='interrupted'&&$('#send').disabled",20000);
    }

    void start202() throws Exception {
        js("closePanel();fresh();proj().readonly=false;proj().restricted=false;state.model=null;state.effort=null;syncSelection()");
        check("new full access is visible","service.fullAccess&&fullAccess(proj(),current())&&$('#permission').classList.contains('fullAccess')",1200);
        js("state.qa202='process-'+nonce();input.value=state.qa202+' 独立验收。仅执行一次命令 sleep 12 && pwd，不修改文件，成功后只回复 RESTART_OK。';input.oninput();$('#send').click()");
        check("new task full access","current().running&&current().submitted?.mode==='danger-full-access'&&current().submitted?.approval==='never'",30000);
        js("state.markTurn=current().turn;input.value='恢复检查 🧪';input.oninput();save()");
        check("confirmed task and saved draft","current().turn===state.markTurn&&JSON.parse(readState()).markTurn===state.markTurn",800);
    }
    void restore202() throws Exception {
        check("recovered task and IME draft","current()?.turn===state.markTurn&&input.value==='恢复检查 🧪'&&current().remote",5000);
        log.append("\nRecovered while running "+js("current().running===true"));
        check("after force-stop finished exactly once","!current().running&&current().loaded&&current().messages.filter(m=>m.id===state.markTurn&&m.a.includes('RESTART_OK')&&m.status==='completed').length===1",85000);
        js("input.value='续聊验收，只执行一次命令 su -c \"id -u\"，若输出为 0 仅回复 ROOT_OK。';input.oninput();$('#send').click()");
        check("resumed without approval","current().running&&current().turn!==state.markTurn&&current().submitted?.approval==='never'&&!current().approval",30000);
        js("input.value='排队测试，只执行一次 pwd，成功后只回复 QUEUED202';input.oninput();dispatchAction('taskOptions');dispatchAction('enqueue')");
        check("queued with same full mode","current().queue?.[0]?.full===true",2000);
        check("queued response and root operation","!current().running&&!current().pending&&current().queue.length===0&&current().messages.some(m=>m.a.includes('ROOT_OK')&&m.steps?.length)&&current().messages.some(m=>m.a.includes('QUEUED202')&&m.steps?.length)",135000);
        check("no duplicate across process death","current().loaded&&current().messages.length===3&&new Set(current().messages.map(m=>m.id)).size===3",5000);
    }
    void capturePanel(int percent)throws Exception{
        SystemClock.sleep(160);
        if(!w.hasWindowFocus())throw new AssertionError("test lost foreground");
        android.graphics.Bitmap bitmap=getUiAutomation().takeScreenshot();
        if(bitmap==null||!w.hasWindowFocus())throw new AssertionError("no test screenshot");
        java.io.File dest=new java.io.File(getTargetContext().getCacheDir(),"panel"+percent+".png");
        try(java.io.FileOutputStream f=new java.io.FileOutputStream(dest)){
            android.graphics.Bitmap small=android.graphics.Bitmap.createScaledBitmap(bitmap,360,bitmap.getHeight()*360/bitmap.getWidth(),true);
            small.compress(android.graphics.Bitmap.CompressFormat.PNG,100,f);
            small.recycle();
        }finally{bitmap.recycle();}
    }
    void panelTest() throws Exception {
        js("closePanel();state.pid=0;state.browse=state.hub=false;state.mode='dark';state.skin='codex';go(null);input.value='';input.oninput();theme()");
        check("no microphones or voice controls","!document.querySelector('#right,[data-a=voice],[data-a=hubVoice]')&&$('#send').disabled&&$('#send').dataset.a==='send'&&$('#threadMore').offsetWidth>0",1800);
        js("input.value='豆包输入法，中文标点。\\n换行 🎙';input.oninput()");
        check("IME text enables send","!$('#send').disabled&&proj().homeDraft===input.value",1000);
        js("input.value='';input.oninput();window.previewProject={name:'工作计划',cwd:'~/qa',chats:[{id:777,created:1,remote:'demo',loaded:true,title:'移动端交互检查',draft:'',messages:[{id:'demo1',q:'怎么确认侧边栏的过渡是连续的？',a:'从屏幕左侧缓慢向右拖动，停在不同位置观察透明度和边缘。\\n\\n**检查过渡效果**\\n\\n先看背景能否平滑透过，再看文字与图标是否一起淡入。\\n\\n拖到一半后，松手或反向滑动。',status:'completed'}]}]};window.keepProjects=state.projects;window.keepProfile=service.profile;service.profile={name:'验收账户',username:'tester'};state.projects=[previewProject];go(777);");
        SystemClock.sleep(550);
        double den=w.getResources().getDisplayMetrics().density;
        int width=(int)Math.round(Double.parseDouble(js("aside.getBoundingClientRect().width"))*den);
        int y=w.getHeight()/2;
        long t=SystemClock.uptimeMillis();
        touch(t,0,40,y);
        for(int p:new int[]{10,28,50,75,95,100}){
            touch(t,2,40+width*p/100,y);
            SystemClock.sleep(100);
            log.append("\nDrawer "+p+"% "+js("[!!slide?.active,getComputedStyle(aside).opacity,Math.round(aside.getBoundingClientRect().right),getComputedStyle(aside).maskImage!=='none']"));
            if(p==28||p==50||p==75||p==100)capturePanel(p);
        }
        touch(t,1,width+40,y);SystemClock.sleep(390);
        check("drawer fully visible","!slide&&body.classList.contains('drawer')&&getComputedStyle(aside).opacity==='1'&&Math.abs(aside.getBoundingClientRect().left)<1",1500);
        t=SystemClock.uptimeMillis();
        touch(t,0,width-12,y);touch(t,2,width/2,y);SystemClock.sleep(90);touch(t,3,width/2,y);
        check("gesture cancel returns to open","!slide&&body.classList.contains('drawer')&&getComputedStyle(aside).opacity==='1'",1500);
        t=SystemClock.uptimeMillis();touch(t,0,width-12,y);touch(t,2,72,y);touch(t,1,44,y);
        check("swipe close with no residual layer","!body.classList.contains('open')&&!slide&&getComputedStyle(aside).opacity==='0'&&getComputedStyle(aside).visibility==='hidden'",2000);
        js("state.projects=keepProjects;service.profile=keepProfile;state.pid=0;go(null);for(let i=0;i<100;i++){drawer();closePanel()}");
        check("100 drawer cycles","!body.classList.contains('sliding')&&!body.classList.contains('open')",2000);
    }

    void suggestions() throws Exception {
        js("state.pid=1;delete proj().hideLocalTopics;go(null);toggleDeck()");
        check("three scoped memory cards","ideas.length===3&&ideas.every(row=>row[3]==='Codex 本地记忆')&&document.querySelectorAll('.idea').length===3",4000);
        js("window.lastPrompts=ideas.map(x=>x[2]);input.value='keep this';input.oninput();$('.moreIdeas').click()");
        check("shuffle preserves the draft","input.value==='keep this'&&ideas.length===3&&ideas.every(x=>!lastPrompts.includes(x[2]))",4000);
        js("window.lastPrompts=ideas.map(x=>x[2]);toggleDeck();toggleDeck()");
        check("reopening changes suggestions","ideas.length===3&&ideas.every(x=>!lastPrompts.includes(x[2]))",4000);
        js("window.lastPrompts=ideas.map(x=>x[2]);go(null)");
        check("new visit","ideas.length===3&&ideas.every(x=>!lastPrompts.includes(x[2]))&&input.value==='keep this'",4000);
        js("toggleDeck();window.chosenIdea=ideas[1][2];$('.idea[data-a=\"idea:1\"]').click()");
        check("tap appends without sending","!current()&&input.value.startsWith('keep this')&&input.value.endsWith(chosenIdea)",1000);
        js("input.value='';input.oninput();input.blur();editMemory();$('#localTopics').checked=false;$('#sheet form').requestSubmit()");
        check("per-project switch","proj().hideLocalTopics&&ideas.every(x=>x[3]!=='Codex 本地记忆')",1200);
        js("delete proj().hideLocalTopics;go(null);state.pid=0;go(null);toggleDeck()");
        check("project switch isolates delayed result","ideas.length===3&&ideas[0][3]==='Codex 本地记忆'&&proj().name==='Pixel Codex'",4500);
        js("state.pid=1;go(null);toggleDeck()");
        check("return to memory cards","ideas.length===3&&ideas.every(x=>x[3]==='Codex 本地记忆')",4000);
        SystemClock.sleep(2000);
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
        pickDirectory();
        check("associate existing directory","proj().name==='QA'&&proj().chats.some(c=>c.remote)&&!proj().refreshing",6000);
        js("proj().readonly=true;go(proj().chats.find(c=>c.remote&&c.title.includes('安装验收')).id)");
        check("resume CLI thread","current()?.loaded&&current().messages[0]?.a.includes('PIXEL_LINK_73')",10000);
    }

    void pickDirectory() throws Exception {
        js("closePanel();go(null);make();$('#projectName').value='保留名称';$('#chooseFolder').click()");
        check("folder list only; root rejected","!$('#projectPath')&&$('#folderList .folderItem')&&$('#useFolder').disabled",5000);
        js("$('#folderCancel').click()");
        check("cancel keeps name","$('#projectName').value==='保留名称'&&!$('#newProject').hidden",1000);
        js("$('#projectName').value='';$('#chooseFolder').click()");
        String[] parts=cwd.split("/home/",2)[1].split("/");
        for(String part:parts){
            String item="Array.from(document.querySelectorAll('.folderItem span')).find(n=>n.textContent==="+JSONObject.quote(part)+")";
            check("visible child",item,4000);
            js(item+".click()");
        }
        check("choose folder","!$('#useFolder').disabled&&$('#folderTrail').textContent.endsWith("+JSONObject.quote(parts[parts.length-1])+")",4000);
        js("$('#useFolder').click()");
        check("folder name auto-filled","$('#projectName').value==="+JSONObject.quote(parts[parts.length-1]),900);
        js("$('#chooseFolder').click();navigateBack()");
        check("android back moves up","$('#folderList .folderItem')&&$('#folderTrail').textContent.endsWith("+JSONObject.quote(parts[parts.length-2])+")",3000);
        js("$('#folderCancel').click();$('#projectName').value='QA';$('#newProject').requestSubmit()");
        check("selected cwd","proj().name==='QA'&&proj().cwd==="+JSONObject.quote(cwd),6000);
    }

    void tapVisibleButton(String selector) throws Exception {
        String rect="$("+JSONObject.quote(selector)+").getBoundingClientRect()";
        check("button visible above keyboard",rect+".top>=0&&"+rect+".bottom<=innerHeight-parseFloat(getComputedStyle(body).getPropertyValue('--bot'))",2500);
        int[] pos=new int[2];
        runOnMainSync(()->w.getLocationOnScreen(pos));
        int x=pos[0]+Integer.parseInt(js("Math.round(("+rect+".left+"+rect+".width/2)*devicePixelRatio)"));
        int y=pos[1]+Integer.parseInt(js("Math.round(("+rect+".top+"+rect+".height/2)*devicePixelRatio)"));
        if(!w.hasWindowFocus())throw new AssertionError("test lost focus");
        long t=SystemClock.uptimeMillis();
        for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
            MotionEvent event=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,x,y,0);
            event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            try{
                if(!getUiAutomation().injectInputEvent(event,true))throw new AssertionError("system tap failed");
            }finally{event.recycle();}
            SystemClock.sleep(70);
        }
    }
    void createFolderTest() throws Exception {
        String child="文件夹验收 204-"+System.currentTimeMillis();
        log.append("\nCreatedName "+child);
        js("state.mode='dark';theme();go(null);make();$('#projectName').value='我的测试项目';$('#chooseFolder').click()");
        check("new folder allowed at home","$('#folderTrail').textContent==='~/'&&!$('#newFolder').disabled&&$('#useFolder').disabled",4000);
        SystemClock.sleep(450);capturePanel(204);
        tapControl("#newFolder");
        check("prefill project name","$('#folderName')?.value==='我的测试项目'&&document.activeElement===$('#folderName')",3000);
        js("navigateBack()");
        check("back returns to same directory","$('#folderTrail').textContent==='~/'&&!$('#newFolder').disabled&&$('#projectName').value==='我的测试项目'",3000);
        for(String leaf:cwd.split("/home/",2)[1].split("/")){
            String item="Array.from(document.querySelectorAll('.folderItem span')).find(n=>n.textContent==="+JSONObject.quote(leaf)+")";
            check("child available",item,4000);js(item+".click()");
        }
        check("can create inside linked folder","!$('#newFolder').disabled&&$('#useFolder').disabled&&$('#useFolder').textContent.includes('关联')",4000);
        SystemClock.sleep(520);tapControl("#newFolder");
        check("name and keyboard","$('#folderName')?.value==='我的测试项目'&&body.classList.contains('ime')",4500);
        js("$('#folderName').value='  ';$('#folderName').oninput()");
        check("empty name rejected","$('#folderForm .primary').disabled",1000);
        js("$('#folderName').value='../bad';$('#folderName').oninput();$('#folderForm').requestSubmit()");
        check("traversal rejected","$('#folderError').textContent.includes('不能')",1000);
        js("$('#folderName').value='qa.txt';$('#folderName').oninput();$('#folderForm').requestSubmit()");
        check("existing file not replaced","$('#folderError').textContent.includes('已存在')&&!$('#folderForm .primary').disabled",4000);
        js("window.child204="+JSONObject.quote(child)+";$('#folderName').value=child204;$('#folderName').oninput()");
        SystemClock.sleep(520);capturePanel(205);
        check("keyboard still visible","body.classList.contains('ime')",1500);
        tapVisibleButton("#folderForm .primary");
        check("created path selected and project name retained","!$('#newProject').hidden&&$('#projectName').value==='我的测试项目'&&$('#chooseFolder small')?.textContent.endsWith('/'+child204)",5000);
        js("$('#projectName').value='';$('#chooseFolder').click();navigateBack()");
        check("new folder listed","[...document.querySelectorAll('.folderItem span')].some(n=>n.textContent===child204)",5000);
        js("$('#newFolder').click();$('#folderName').value=child204;$('#folderName').oninput();$('#folderForm').requestSubmit()");
        check("duplicate rejected","$('#folderError').textContent.includes('已存在')",4000);
        js("$('#folderCancel').click()");
        check("cancel to parent","[...document.querySelectorAll('.folderItem span')].some(n=>n.textContent===child204)",4000);
        js("[...document.querySelectorAll('.folderItem span')].find(n=>n.textContent===child204).click()");
        check("created folder can be used","!$('#useFolder').disabled",4000);
        js("$('#useFolder').click()");
        check("autofill empty project name","$('#projectName').value===child204",1000);
        js("$('#newProject').requestSubmit()");
        check("project opens at created path","proj().cwd==="+JSONObject.quote(cwd+"/"+child)+"&&proj().name===child204&&current()&&!current().remote&&!proj().refreshing&&!proj().failure",9000);
        js("location.reload()");SystemClock.sleep(700);
        check("project directory survives relaunch","window.reconnect&&service&&!connecting&&proj().cwd==="+JSONObject.quote(cwd+"/"+child)+"&&!proj().failure",17000);
    }

    void batchTitles() throws Exception {
        if(!cwd.endsWith("/Projects/pixel-codex-qa-206"))throw new AssertionError("QA project only");
        js("closePanel();state.projects=state.projects.slice(0,2);state.pid=0;go(null);state.mode='dark';theme();window.testP={name:'批量改名验收',cwd:"+JSONObject.quote(cwd)+",collapsed:true,chats:[]};state.projects.push(testP);syncProject(testP)");
        check("only two seeded test sessions","!testP.refreshing&&testP.chats.length===2&&testP.chats.every(c=>c.title.startsWith('验收原名'))",15000);
        js("state.pid=2;go(create().id);input.value='未发送的草稿 206';input.oninput();state.pid=0;go(null);testP.collapsed=true;drawer()");
        SystemClock.sleep(540);tapVisibleButton("#sideTree [data-a='projectMenu:2']");
        check("project action in collapsed non-current branch","$('#sheet .startBatch')&&$('#sheet h3').textContent===testP.name",2400);
        SystemClock.sleep(420);capturePanel(208);tapVisibleButton("#sheet .startBatch");
        check("real queue started","queueFor(testP).report?.running&&queueFor(testP).report.total===2&&$('#hideBatch')",10000);
        js("$('#hideBatch').click();save();location.reload()");
        SystemClock.sleep(800);
        check("recovered after closing and reloading","window.reconnect&&service&&!connecting&&queueFor(state.projects[2]).report?.id",18000);
        js("window.testP=state.projects[2];window.batchState=()=>queueFor(testP).report;drawer();$('#sideTree [data-a=\"projectMenu:2\"]').click();$('#sheet .openBatch').click()");
        check("all titles processed","!batchState().running&&$('#batchPanel .batchEntry')",100000);
        log.append("\nBatch "+js("[batchState().changed,batchState().skipped,batchState().failed,testP.chats.filter(c=>c.remote).map(c=>c.title)]"));
        check("both titles synced","batchState().changed===2&&testP.chats.some(c=>c.title.includes('咖啡')||c.title.includes('美式'))&&testP.chats.some(c=>c.title.includes('图书')||c.title.includes('闭馆'))",4000);
        check("draft and foreground project intact","state.pid===0&&testP.chats.find(c=>!c.remote)?.draft==='未发送的草稿 206'",2000);
        SystemClock.sleep(450);capturePanel(209);
        tapVisibleButton("#undoBatch");
        check("restored both previous titles","batchState().undo&&!batchState().running&&batchState().changed===2&&testP.chats.filter(c=>c.remote).every(c=>c.title.startsWith('验收原名'))",22000);
        js("closePanel();state.projects=state.projects.slice(0,2);state.pid=0;go(null)");
    }

    void panTitles() throws Exception {
        js("closePanel();window.originalProjects=state.projects;state.pid=0;window.tempProfile=service.profile;service.profile={name:'验收',username:'tester'};state.projects=[{name:'标题验收',chats:['整理照片','整理本周咖啡店销售报表并标注最高成本','十二月社区图书馆读者归还提醒文案与借阅统计表'].map((title,i)=>({title,id:801+i,draft:'',named:true,created:1,messages:[]}))}];go(null);drawer()");
        check("two clipped titles measured","document.querySelectorAll('#sideTree .rolling').length===2",4000);
        js("window.pans=[...document.querySelectorAll('#sideTree .titleWindow')];window.offset205=()=>pans[1].firstElementChild.getBoundingClientRect().left-pans[1].getBoundingClientRect().left;window.end205=()=>pans[1].firstElementChild.getBoundingClientRect().right-pans[1].getBoundingClientRect().right");
        check("short title and initial position stable","!pans[0].classList.contains('rolling')&&Math.abs(offset205())<1",900);
        SystemClock.sleep(340);capturePanel(206);
        check("visible title actually moves","offset205()<-6&&end205()>2",6000);
        log.append("\nMoving "+js("[offset205(),end205(),getComputedStyle(pans[1].firstElementChild).animationTimingFunction]"));
        check("last character visible without clipping","end205()<=0.5&&end205()>-1.1",8500);
        SystemClock.sleep(360);capturePanel(207);
        check("holds at the end","Math.abs(end205())<=1.1&&pans[0].firstElementChild.getAnimations().length===0",700);
        check("returns to first character","Math.abs(offset205())<=1",10000);
        js("closePanel();state.projects=originalProjects;service.profile=tempProfile;state.pid=0;go(null)");
    }

    void titles() throws Exception {
        js("go(create().id);proj().readonly=true;state.model=null;state.effort=null;syncSelection();input.value='麻烦你帮我想想，给社区咖啡店做一份每周销售趋势表，应该列哪些字段？只回四个字段名，不用工具。';input.oninput();$('#send').click()");
        check("first instruction accepted","current()?.remote&&current().submitted",28000);
        check("first reply and background title complete","!current().running&&current().loaded&&!current().titlePending",65000);
        log.append("\nFirst "+js("[current().named,current().title.slice(0,26),current().messages.length]"));
        check("AI named once without extra messages","current().named&&/咖啡|销售|周销/.test(current().title)&&current().title.length<=24&&current().messages.length===1",2000);
        js("window.first205=current().title;window.orig205=current().remote;input.value='现在改成社区图书馆的借阅管理，重点做逾期还书提醒。写一条简短提醒短信，不再做咖啡店表格。仅返回文案，不用工具。';input.oninput();$('#send').click()");
        check("second turn stays in thread","current().running&&current().remote===orig205",22000);
        check("original title retained on follow-up","!current().running&&current().loaded&&current().title===first205&&current().messages.length===2",55000);
        js("window.chat205=current();go(create().id);input.value='别处的草稿';input.oninput();drawer();window.row205=document.querySelector('[data-a=\"thread:'+state.pid+':'+chat205.id+'\"]');row205.scrollIntoView({block:'center'})");
        SystemClock.sleep(620);
        int[] pos=new int[2];runOnMainSync(()->w.getLocationOnScreen(pos));
        int x=pos[0]+Integer.parseInt(js("Math.round((row205.getBoundingClientRect().left+80)*devicePixelRatio)"));
        int y=pos[1]+Integer.parseInt(js("Math.round((row205.getBoundingClientRect().top+20)*devicePixelRatio)"));
        if(!w.hasWindowFocus())throw new AssertionError("test lost focus");
        long t=SystemClock.uptimeMillis();
        for(int a:new int[]{0,1}){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),a,x,y,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            getUiAutomation().injectInputEvent(e,true);e.recycle();SystemClock.sleep(a==0?760:350);
        }
        check("system long press targets another conversation","$('#sheet .aiTitle')&&body.classList.contains('modal')&&$('#sheet .titlePreview').textContent===first205&&current()!==chat205",3000);
        tapVisibleButton("#sheet .aiTitle");
        check("recap received","$('#titleResult')||$('#sheet h3').textContent.includes('未能')",49000);
        log.append("\nRetitle "+js("[$('#sheet h3').textContent,chat205.title.slice(0,26),$('#titleResult p')?.textContent.slice(0,120)]"));
        check("summary reflects topic change","$('#titleResult')&&/图书|还书|借阅|逾期/.test(chat205.title)&&$('#titleResult strong').textContent===chat205.title",2000);
        check("other draft unchanged","input.value==='别处的草稿'&&!current().remote&&chat205.messages.length===2&&chat205.remote===orig205",1200);
        js("closePanel();state.expected205=chat205.title;go(chat205.id);save();location.reload()");
        SystemClock.sleep(1000);
        check("persisted title and no extra turns","window.reconnect&&service&&!connecting&&current()?.loaded&&current().title===state.expected205&&current().messages.length===2&&current().named",20000);
    }

    void names() throws Exception {
        js("window.testDir=proj().cwd;drawer();$('#sideTree .here [data-a^=projectMenu]').click();$('#sheet [data-a^=editProject]').click();$('#editName input').value='验收项目';$('#editName').requestSubmit()");
        check("rename project","proj().name==='验收项目'&&proj().cwd===testDir&&$('#workdir').innerText.includes('验收项目')",1300);
        js("manage();$('#sheet [data-a=renameProject]').click();$('#editName input').value='QA';$('#editName').requestSubmit();fresh();dispatchAction('more');$('#sheet [data-a=renameChat]').click();$('#editName input').value='草稿验收';$('#editName').requestSubmit()");
        check("named draft","current().title==='草稿验收'&&hasContent(current())&&proj().name==='QA'",1000);
        js("window.testChat=current().id;input.value='会话命名验收。请只回复 NAME_OK，不调用工具。';input.oninput();send()");
        check("first send with draft name","!!current().remote&&!current().pendingName&&current().messages.some(m=>m.a.includes('NAME_OK')&&m.status==='completed')",50000);
        js("window.testRemote=current().remote;syncProject(proj())");
        check("draft title synced","!proj().refreshing&&current().named&&current().title==='草稿验收'",6000);
        js("drawer();document.querySelector('[data-a=\"editChat:'+state.pid+':'+testChat+'\"]').click();$('#editName input').value='新名称 · 保存后';$('#editName').requestSubmit()");
        check("rename existing conversation","current().title==='新名称 · 保存后'&&current().remote===testRemote&&current().id===testChat",8000);
        js("dispatchAction('renameProject');$('#editName input').value='项目重命名验收';$('#editName').requestSubmit();location.reload()");
        SystemClock.sleep(800);
        check("both names persist and original thread reloads","window.reconnect&&service&&!connecting&&proj().name==='项目重命名验收'&&proj().cwd==="+JSONObject.quote(cwd)+"&&current()?.loaded&&current().title==='新名称 · 保存后'&&current().messages.some(m=>m.a.includes('NAME_OK'))",18000);
        js("dispatchAction('renameProject');$('#editName input').value='QA';$('#editName').requestSubmit();state.projects=state.projects.slice(0,2);state.pid=0;go(null)");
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

    android.view.accessibility.AccessibilityNodeInfo findNode(android.view.accessibility.AccessibilityNodeInfo n,String text){
        if(n==null || !"local.pixelagent.photolink".contentEquals(String.valueOf(n.getPackageName())))return null;
        if(text.equals("input") ? "android.widget.EditText".contentEquals(n.getClassName()) : text.equals(String.valueOf(n.getText())))return n;
        for(int j=0;j<n.getChildCount();j++){
            android.view.accessibility.AccessibilityNodeInfo child=findNode(n.getChild(j),text);
            if(child!=null)return child;
        }
        return null;
    }
    void referenceButton(String label) throws Exception {
        for(int j=0;j<35;j++){
            SystemClock.sleep(180);
            android.view.accessibility.AccessibilityNodeInfo n=findNode(getUiAutomation().getRootInActiveWindow(),label);
            if(n==null)continue;
            if(label.equals("input")){
                Bundle val=new Bundle();val.putCharSequence(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,cwd+"/qa.txt");
                if(n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SET_TEXT,val))return;
            }else if(n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))return;
        }
        throw new AssertionError("missing reference control "+label);
    }
    void referenceTest() throws Exception {
        js("fresh();choose('group')");
        referenceButton("粘贴完整路径");
        referenceButton("input");
        referenceButton("加入列表");
        referenceButton("确认并返回 Pixel Codex");
        check("real PX group returned without sending","current().files?.length===1&&/^PX-[0-9a-f]{16}$/.test(current().files[0].px)&&!current().remote",12000);
        js("dispatchAction('dropFile:0');closePanel();go(null)");
    }

    void flowTest() throws Exception {
        js("closePanel();fresh();proj().readonly=true;state.model=null;state.effort=null;input.value='仅用于只读验收，勿调用工具。简单描述雨后的城市，限三句话。';input.oninput();send()");
        check("accepted first test task","current()?.running&&current().turn",25000);
        js("window.first=current().turn;input.value='请把回答改为只写 FLOW_OK。';input.oninput();submitExtra('steer')");
        check("steer accepted","!current().steering&&!input.value",7000);
        js("input.value='另一次只读验收，不调用工具，仅回复 QUEUE_OK';input.oninput();submitExtra('enqueue')");
        check("one waiting turn","current().queue?.length===1",800);
        check("native monitor tracking","!!current().dispatchId",1000);
        if(!getTargetContext().getSharedPreferences("watch",0).contains(js("current().dispatchId").replace("\"","")))
            throw new AssertionError("native task registration");
        log.append("\nPASS native task registration");
        js("window.taskOwner=current();go(null)");
        check("new turn submitted exactly once","taskOwner.turn!==first&&taskOwner.queue.length===0",95000);
        check("completed outside thread","!taskOwner.running&&taskOwner.messages.some(m=>m.a.includes('QUEUE_OK')&&m.status==='completed')",95000);
        js("go(taskOwner.id);loadCurrent(true)");
        check("two distinct turns","!current().loading&&current().messages.filter(m=>m.status==='completed').length===2",10000);
        js("activity()");
        check("task history on device","$('#tasksList').textContent.includes('已完成')",8000);
        SystemClock.sleep(5100);
        boolean complete=false;
        for(android.service.notification.StatusBarNotification item:getTargetContext().getSystemService(android.app.NotificationManager.class).getActiveNotifications()){
            if(item.getTag()!=null && item.getTag().equals(js("taskOwner.dispatchId").replace("\"","")))complete=true;
        }
        if(!complete)throw new AssertionError("completion notification");
        log.append("\nPASS per-task notification");
    }

    void workbench() throws Exception {
        check("context from local rollout","percent(current().usage)>0&&$('#meter').innerText.includes('%')",4000);
        js("usagePanel()");
        check("account limits","$('#quota progress')&&$('#quota').innerText.includes('Token')",42000);
        js("closePanel();window.testHtml=markdown('|a|b|\\n|---|---|\\n|1|2|\\n\\n[link](https://example.org)\\n\\n```js\\nconst n=2;\\n```\\n\\n<img src=x>\\n\\n$x^2$');flow.innerHTML='<div class=\"reply rich\">'+testHtml+'</div>';typeset()");
        check("offline table link syntax math + HTML escaped","flow.querySelector('table')&&flow.querySelector('[data-url]')&&flow.querySelector('.hljs-keyword')&&flow.querySelector('.katex')&&!flow.querySelector('img')",3000);
        js("render(false);search();$('#searchScope').value=String(state.pid);$('#needle').value='PIXEL_LINK_73';fullSearch()");
        check("search includes session on disk","hits.some(h=>h.turn)",10000);
        js("dispatchAction('hit:'+hits.findIndex(h=>h.turn))");
        check("search opens exact turn","!!flow.querySelector('.located')",3000);
        js("current().stars=[];messageMenu(0);replyAction('star');search();fullSearch('stars')");
        check("starred turn","hits.length>0",2000);
        js("closePanel();activity()");
        check("task ledger","$('#tasksList')&&!$('#tasksList').innerText.includes('正在读取')&&!$('#tasksList').innerText.includes('离线')",5000);
        js("closePanel();addFiles(current(),[{px:'PX-0000000000000001',name:'A'},{px:'PX-0000000000000002',name:'B'}]);dispatchAction('upFile:1');closePanel();location.reload()");
        SystemClock.sleep(700);
        check("ordered reference draft restored","window.reconnect&&service&&current()?.loaded&&current().files[0].name==='B'",16000);
        js("preview();dispatchAction('dropFile:1');dispatchAction('dropFile:0');results()");
        check("results access","$('#outPath')&&current().files.length===0",1000);
        js("closePanel();openLocal('./qa.txt')");
        check("verified local output","!!$('#sheet [data-a^=openOut]')",4000);
        js("closePanel();go(null)");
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
        js("proj().readonly=false;proj().restricted=true;state.qaMark='PIXEL_RESTORE_CHECK_'+nonce();input.value=state.qaMark+' 进程恢复验收。只请求一次 apply_patch 在当前目录新增 pixel-recovery-check.txt，仅一行 TEST。若被拒绝就停止，不要尝试其他命令。';input.oninput();send()");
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
