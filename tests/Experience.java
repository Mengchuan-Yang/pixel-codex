package local.pixelagent.codexqa200;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.PixelCopy;
import android.view.ViewGroup;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;

/** All taps and snapshots stay inside the QA app's synthetic workspace. */
final class Experience {
    final Check t;
    final MainActivity host;
    final float density;
    Experience(Check t,MainActivity a){
        this.t=t;host=a;density=t.w.getResources().getDisplayMetrics().density;
    }
    void waitMs(long ms){SystemClock.sleep(ms);}
    String js(String expr)throws Exception{return t.js(expr);}
    void ok(String name,String expr)throws Exception{t.check(name,expr,2400);}
    void tap(String selector)throws Exception{t.press272(selector);}
    void screen(int id)throws Exception{screen(id,false);}
    void screen(int id,boolean nativePixels)throws Exception{
        screen(id,nativePixels,host.getWindow());
    }
    void screen(int id,boolean nativePixels,android.view.Window window)throws Exception{
        waitMs(380);
        if(!window.getDecorView().hasWindowFocus())throw new AssertionError("QA out of focus");
        int width=t.w.getWidth(),height=t.w.getHeight();
        int output=nativePixels?width:360;
        Bitmap bitmap=Bitmap.createBitmap(output,height*output/width,Bitmap.Config.ARGB_8888);
        ArrayBlockingQueue<Integer> result=new ArrayBlockingQueue<>(1);
        try{
            t.runOnMainSync(()->{
                int[] xy=new int[2];
                t.w.getLocationInWindow(xy);
                android.graphics.Rect r=new android.graphics.Rect(xy[0],xy[1],xy[0]+width,xy[1]+height);
                PixelCopy.request(window,r,bitmap,result::offer,new Handler(Looper.getMainLooper()));
            });
            if(!Integer.valueOf(PixelCopy.SUCCESS).equals(result.poll(4,TimeUnit.SECONDS)))
                throw new AssertionError("window capture");
            try(FileOutputStream out=new FileOutputStream(new File(host.getCacheDir(),"panel"+id+".png"))){
                bitmap.compress(Bitmap.CompressFormat.PNG,100,out);
            }
        }finally{bitmap.recycle();}
    }
    void resize(int w,int h,int scale){
        t.runOnMainSync(()->{
            ViewGroup.LayoutParams layout=t.w.getLayoutParams();
            layout.width=w<0?-1:Math.round(w*density);
            layout.height=h<0?-1:Math.round(h*density);
            t.w.setLayoutParams(layout);
            t.w.getSettings().setTextZoom(scale);
        });
        waitMs(550);
    }
    void run()throws Exception{
        js("window.real280=rpc;window.qa280Save=save");
        t.testData271();
        try(InputStream f=host.getAssets().open("ui280.js")){
            js(new String(f.readAllBytes(),StandardCharsets.UTF_8));
        }
        js("window.lens321=node=>{const style=getComputedStyle(node,'::after');return style.filter+' '+style.backdropFilter}");
        ok("synthetic workspace","window.qa280&&proj().name==='拾光手记'");
        try{switch(t.part){
        case "uxGlass": js("settings()");tap("[data-a=\"skin:glass\"]");ok("glass palette","body.dataset.skin==='glass'");tour(510);break;
        case "uxGestures": gestures();break;
        case "uxFind": findInPage();break;
        case "uxDirectory": directory();break;
        case "uxExport": exportFile();break;
        case "uxFiles": files();break;
        case "uxWalk": readingCycles(40);break;
        case "uxProbe": readingCycles(3);break;
        case "uxUndo": undoClear();break;
        case "uxRecent": recent();break;
        case "uxDrafts": drafts();break;
        case "uxPersist": persist();break;
        case "uxRecovery": recoverRenderer();break;
        case "uxFocus": readingMode();break;
        case "uxPull": pullDrawer();break;
        case "uxSplit": split();break;
        case "uxBench": benchmark();break;
        case "uxTimeline": timeline();break;
        case "uxStream": streaming();break;
        case "uxAnchor": anchor();break;
        case "uxJournal": journal();break;
        case "uxCompare": compare();break;
        case "uxSearch": search();break;
        case "uxEndurance": readingCycles(100);break;
        case "uxHub": hubShortcuts();break;
        case "uxReview": acceptance();break;
        case "uxResume": resumeWorkspace();break;
        case "uxLiquid": liquid();break;
        case "uxGradients": gradients();break;
        case "uxReplies": replies();break;
        case "uxCorners": drawerCorners();break;
        case "uxOptics": drawerGlass();break;
        case "uxEditor": editor();break;
        case "uxIdle": idle();break;
        case "uxPower": new LifecycleChecks(this).power();break;
        case "uxLive": new LifecycleChecks(this).live();break;
        case "uxCold": new LifecycleChecks(this).cold();break;
        case "uxResident": resident();break;
        case "uxResidentIdle":
            try{
                t.runOnMainSync(()->WorkspaceSession.set(host,true));
                awaitSession(true);
                idle();
                awaitSession(true);
            }finally{t.runOnMainSync(()->WorkspaceSession.set(host,false));}
            break;
        case "uxTerminalIcons": terminalIcons();break;
        case "uxTerminal": terminal();break;
        case "uxNav": navGeometry();break;
        case "uxFrames": frames(false);break;
        case "uxMoreFrames": frames(true);break;
        case "uxEdges": edgeProbe();break;
        case "uxSheetFade": sheetFade();break;
        case "uxBase": tour(500); break;
        default: throw new AssertionError("unknown experience suite");
        }
        }finally{
            t.log.append("\nQA status "+js("[errors271.slice(-3),body.className,state.skin,innerWidth,innerHeight,!!grip]"));
        }
        ok("no page errors","!errors271.length");
    }
    void drag(String target,int dx,int dy,boolean cancel)throws Exception{
        waitMs(380);
        String sel=JSONObject.quote(target);
        org.json.JSONArray point=new org.json.JSONArray(js("(()=>{const r=$("+sel+").getBoundingClientRect();return [r.x+r.width*.47,r.y+r.height*.5]})()"));
        int x=(int)Math.round(point.getDouble(0)*density),y=(int)Math.round(point.getDouble(1)*density);
        if(target.equals("#stage"))x=Math.round(38*density);
        long t0=SystemClock.uptimeMillis();
        t.touch(t0,0,x,y);
        for(int i=1;i<=15;i++){
            waitMs(20);
            t.touch(t0,2,x+Math.round(dx*density*i/15),y+Math.round(dy*density*i/15));
        }
        waitMs(130);
        t.touch(t0,cancel?3:1,x+Math.round(dx*density),y+Math.round(dy*density));
        waitMs(450);
    }
    void gestures()throws Exception{
        js("settings()");
        tap("[data-a='skin:glass']");
        ok("changed palette without closing","body.dataset.skin==='glass'&&body.classList.contains('modal')");
        tap("[data-size='20']");
        ok("reader text scale","state.readSize===20&&getComputedStyle($('.reply')).fontSize==='20px'");
        tap("#reduceMotion");
        ok("reduce motion","body.classList.contains('reduceMotion')&&$('#reduceMotion').ariaChecked==='true'");
        tap("#reduceMotion");
        tap("[data-a='mode:light']");
        ok("light preview","body.dataset.mode==='light'");
        js("sheet.scrollTop=0");
        drag(".sheetHead",0,34,false);
        ok("short pull returns home","body.classList.contains('modal')&&!grip&&!body.classList.contains('dragSheet')");
        drag(".sheetHead",0,160,true);
        ok("cancel restores sheet","body.classList.contains('modal')&&!grip");
        drag(".sheetHead",0,168,false);
        ok("downward gesture closes panel","!body.classList.contains('open')&&!grip");
        js("editDocument(proj(),'验收.md',{text:'初稿'});$('.sourceEditor').value='未保存的修改';$('.sourceEditor').dispatchEvent(new Event('input'))");
        drag(".sheetHead",0,155,false);
        ok("gesture guarded dirty editor","$('#sheetTitle').textContent.includes('未保存')&&$('[data-do=stay]')");
        tap("[data-do=stay]");
        ok("draft protected","$('.sourceEditor').value==='未保存的修改'");
        js("$('.sourceEditor').value='初稿';closePanel();state.mode='dark';theme();go(42)");
        drag("#stage",240,2,false);
        ok("drawer from transcript","body.classList.contains('drawer')&&!slide");
        drag("aside",-212,1,false);
        ok("drawer released","!body.classList.contains('open')&&!slide");
        js("preferences()");
        tap(".sheetClose");
        ok("explicit close","!body.classList.contains('modal')");
        resize(320,540,125);
        js("sc.scrollTop=0");
        waitMs(600);
        ok("no lingering pull hint","!atEnd()&&getComputedStyle(pull).opacity==='0'");
        for(String mode:new String[]{"dark","light"}){
            for(String skin:new String[]{"codex","glass","ink","pixel"}){
                js("state.mode='"+mode+"';state.skin='"+skin+"';theme();settings()");
                waitMs(425);
                ok(mode+" "+skin+" appearance fits 320","sheet.scrollWidth<=sheet.clientWidth+1&&$('.skins').scrollWidth<=$('.skins').clientWidth+1");
                js("closePanel();drawer()");
                waitMs(390);
                ok(mode+" "+skin+" drawer fits 320","aside.scrollWidth<=aside.clientWidth+1&&$('#list').getBoundingClientRect().bottom<=$('#dock').getBoundingClientRect().top+4");
                js("closePanel()");
                waitMs(350);
            }
        }
    }
    void findInPage()throws Exception{
        js("qa280.findFixture()");
        waitMs(450);
        js("window.origin330=sc.scrollTop");
        tap("#threadDirectory");
        js("qa280.filter('青苔🌱')");
        ok("across markup, excluding steps and paragraph breaks","$('#turnCount').textContent==='4 条匹配'&&document.querySelectorAll('#turnList mark').length>=4");
        screen(830);
        tap("[data-result='1']");
        ok("linked text spans two nodes","atFind('r22')&&selectedFind().toString()==='青苔🌱'&&selectedFind().startContainer!==selectedFind().endContainer&&exposedFind()");
        ok("chronological count and nearby highlight","$('#findCount').textContent==='4 / 6'&&CSS.highlights.get('found-near').size===1");
        screen(831);
        tap("#findNext");
        ok("second occurrence in same turn","atFind('r22')&&$('#findCount').textContent==='5 / 6'&&exposedFind()");
        tap("#findNext");
        ok("opens long reply","atFind('r55')&&$('.located details.long').open&&exposedFind()");
        tap("#findNext");
        ok("wrap to first question","atFind('r7')&&$('#findCount').textContent==='1 / 6'&&!!selectedFind().startContainer.parentElement.closest('.user')");
        tap("#findPrev");
        ok("reverse wrap","atFind('r55')&&$('#findCount').textContent==='6 / 6'");
        js("$('#findPrev').click();$('#findPrev').click();$('#findPrev').click()");
        ok("horizontal reveal in folded code","atFind('r9')&&!$('.located .snippet pre').hidden&&$('.located .snippet pre').scrollLeft>0&&exposedFind()");
        screen(832);
        tap("#findList");
        ok("back to directory","$('#turnQuery').value==='青苔🌱'&&body.classList.contains('modal')");
        tap("[data-filter=stars]");
        tap("[data-result='0']");
        ok("filter controls traversal","atFind('r55')&&$('#findCount').textContent==='3 / 3'");
        tap("#findOrigin");
        ok("original point, folds, draft restored","!finding&&$('#findBar').hidden&&!CSS.highlights.has('found-text')&&!CSS.highlights.has('found-near')&&Math.abs(sc.scrollTop-origin330)<2&&$('[data-turn=r9] .snippet pre').hidden&&!$('[data-turn=r55] details.long').open&&input.value===qa280.c.draft");
        js("turnDirectory();$('[data-filter=all]').click();qa280.filter('标记[7].*');$('#turnList [data-result]').click()");
        ok("literal punctuation in table","atFind('r100')&&selectedFind().toString()==='标记[7].*'&&$('#findNext').disabled&&exposedFind()");
        js("window.old330=$('.located').getBoundingClientRect().top");
        tap("#findClose");
        ok("stay at result","!finding&&!$('.located')&&Math.abs($('[data-turn=r100]').getBoundingClientRect().top-old330)<3");
        js("openFind('const places')");
        ok("multi-token syntax colour","selectedFind().toString()==='const places'&&selectedFind().startContainer!==selectedFind().endContainer");
        js("navigateBack();openFind('hiddentarget')");
        ok("metadata only still locates turn","atFind('r120')&&!finding&&!CSS.highlights.has('found-text')");
        js("openFind('青苔🌱',1);qa280.c.messages[22].a='这儿的青苔🌱还在。';paint(current())");
        ok("live row replaced","atFind('r22')&&selectedFind().startContainer.isConnected&&$('#findCount').textContent==='4 / 5'");
        js("go(201);go(42)");
        ok("leaving chat releases ranges","!finding&&!$('.located')&&$('#findBar').hidden&&!CSS.highlights.has('found-text')&&!CSS.highlights.has('found-near')");
        js("focusReading(true);state.mode='light';theme();openFind('青苔🌱',1)");
        ok("focus reading","exposedFind()&&body.classList.contains('focusRead')");
        screen(833);
        resize(320,540,125);
        js("$('#findPrev').click()");
        ok("narrow layout","$('#findBar').scrollWidth<=$('#findBar').clientWidth+1&&$('#findClose').getBoundingClientRect().right<innerWidth&&$('#findPrev').offsetWidth>=44&&exposedFind()");
        screen(834);
        js("navigateBack()");
        ok("back preserves focus read","!finding&&body.classList.contains('focusRead')");
    }
    void directory()throws Exception{
        js("qa280.history();qa280.pages()");
        tap("#threadDirectory");
        ok("365 turns bounded first render","$('#turnCount').textContent==='已读 365 轮'&&document.querySelectorAll('[data-result]').length===50");
        screen(520);
        tap("[data-filter=stars]");
        ok("starred and escaped results","document.querySelectorAll('[data-result]').length===2&&!$('#turnList img')&&$('#turnList').textContent.includes('<img')");
        tap("[data-filter=files]");
        ok("files","$('#turnList').textContent.includes('京都笔记.md')");
        tap("[data-filter=issues]");
        ok("interrupted","$('#turnList').textContent.includes('已停止')");
        tap("[data-filter=code]");
        js("qa280.filter('maple_09')");
        ok("code & case-insensitive search","$('#turnList mark').textContent==='MAPLE_09'");
        screen(521);
        tap("[data-result='0']");
        ok("jump to precise code","$('.located').dataset.turn==='r9'&&$('.located .snippet pre').getBoundingClientRect().top<sc.getBoundingClientRect().bottom&&$('.located .snippet pre').getBoundingClientRect().bottom>sc.getBoundingClientRect().top&&CSS.highlights.has('found-text')");
        ok("draft survives jumping","input.value===qa280.c.draft&&input.value.includes('清单')");
        tap("#threadDirectory");
        ok("query remembered","$('#turnQuery').value==='maple_09'");
        tap("[data-filter=all]");
        js("qa280.filter('暮色长桥')");
        tap("[data-result='0']");
        ok("collapsed response revealed","$('.located details.long').open&&$('.located').dataset.turn==='r55'&&CSS.highlights.has('found-text')");
        screen(522);
        tap("#threadDirectory");
        js("qa280.filter('');qa280.pages('fail')");
        tap("#olderScan");
        ok("history failure recoverable","$('#turnCount').textContent.includes('失败')&&current().older==='page1'");
        js("qa280.pages('cycle')");
        tap("#olderScan");
        ok("cursor loop blocked","$('#turnCount').textContent.includes('重复')&&current().messages.length===365");
        js("qa280.pages('delay');$('#olderScan').click();closePanel();go(201)");
        waitMs(1150);
        ok("late pages cannot change chats","current().id===201&&qa280.c.messages.length===365&&!body.classList.contains('open')");
        js("go(42);turnDirectory();qa280.pages('delay');$('#olderScan').click()");
        waitMs(185);
        js("$('#olderScan').click()");
        ok("stop after current request","current().messages.length===366&&current().older==='page2'&&$('#turnCount').textContent.includes('暂停')");
        js("qa280.pages('ok')");
        tap("#olderScan");
        ok("pagination dedup and order","current().messages.length===367&&current().messages[0].id==='older2'&&current().messages[1].id==='older1'&&!current().older");
        js("qa280.filter('比夏天更早')");
        tap("#selectTurns");
        tap("#selectFound");
        ok("select only results","$('#exportSelected').textContent.includes('2 轮')");
        screen(523);
        tap("#exportSelected");
        ok("chronological export preview","$('#exportPanel pre').textContent.indexOf('问题 2')<$('#exportPanel pre').textContent.indexOf('问题 1')");
        screen(524);
        tap("#backToList");
        ok("back retains selection","$('#exportSelected').textContent.includes('2 轮')");
        js("closePanel();go(201);turnDirectory()");
        ok("selection isolated","!$('#turnQuery').value&&$('.selection').hidden");
    }
    // Query only this QA package's own generated fixture, and remove just that URI.
    void verifyExport(String name,boolean published)throws Exception{
        if(!name.matches("PixelCodex-[0-9]{8}-[0-9]{6}-[0-9a-f]{6}\\.md"))throw new AssertionError("filename");
        android.content.ContentResolver cr=host.getContentResolver();
        android.net.Uri files=android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        try(android.database.Cursor cursor=cr.query(android.provider.MediaStore.setIncludePending(files),
          new String[]{"_id","owner_package_name","is_pending"},"_display_name=?",new String[]{name},null)){
            if(cursor==null)throw new AssertionError("query failed");
            if(!published){
                if(cursor.getCount()!=0)throw new AssertionError("stale pending file");
                t.log.append("\nPASS aborted export discarded");return;
            }
            if(cursor.getCount()!=1||!cursor.moveToFirst()||!host.getPackageName().equals(cursor.getString(1))||cursor.getInt(2)!=0)
                throw new AssertionError("missing export");
            android.net.Uri item=android.content.ContentUris.withAppendedId(files,cursor.getLong(0));
            try(InputStream in=cr.openInputStream(item)){
                String text=new String(in.readAllBytes(),StandardCharsets.UTF_8);
                if(!text.contains("导出开头甲")||!text.contains("桦树🌲".repeat(157000))||
                  !text.endsWith("导出结尾乙🌱\n")||text.contains("私有问题")||text.contains("不可导出")||text.contains("�"))
                    throw new AssertionError("export changed");
                t.log.append("\nPASS published UTF-8 export, length="+text.length());
            }finally{
                if(cr.delete(item,null,null)!=1)throw new AssertionError("QA export cleanup");
            }
        }
    }
    void exportFile()throws Exception{
        js("qa280.largeExport()");
        tap("#exportPanel .modes button:last-child");
        ok("answers only","!$('#exportPanel pre').textContent.includes('私有问题')");
        tap("#writeTranscript");
        t.check("export succeeded","$('#savedTranscript')&&body.classList.contains('modal')",8500);
        String name=js("$('.localPaths [data-path]').dataset.path.split('/').pop()").replace("\"","");
        verifyExport(name,true);
        String pending=js("window.exportToken=nonce();Conversation.begin(exportToken)").replace("\"","");
        ok("exclusive writer","!Conversation.begin(nonce())&&!Conversation.append(nonce(),'拒绝另一份写入')&&Conversation.append(exportToken,'未发布')");
        js("Conversation.cancel(exportToken)");
        verifyExport(pending,false);
        ok("after cancel closed","!Conversation.finish(exportToken)");
    }
    void files()throws Exception{
        js("qa280.outputs("+JSONObject.quote(t.cwd)+");results()");
        ok("project results visible","$('#fileCount').textContent==='8 个文件'&&document.querySelectorAll('.outputLine').length===8");
        screen(530);
        tap("[data-type=here]");
        ok("only this conversation","document.querySelectorAll('.outputLine').length===2");
        tap("[data-fav='0']");
        ok("star added","$('.favourite').ariaPressed==='true'");
        tap("[data-type=star]");
        ok("favourite only","document.querySelectorAll('.outputLine').length===1");
        tap("[data-type=all]");
        js("qa280.fileQuery('同名')");
        ok("same name distinct folders","document.querySelectorAll('.outputLine').length===2&&$('#outputList').textContent.includes('手记')&&$('#outputList').textContent.includes('收件箱')");
        js("$('#resultOrder').value='dir';$('#resultOrder').dispatchEvent(new Event('change'));qa280.fileQuery('')");
        ok("group by folder","document.querySelectorAll('#outputList h4').length===5");
        screen(531);
        js("qa280.fileQuery('sample.md')");
        tap("[data-a='out:0']");
        ok("verified real Markdown and origin","$('#textResult h2')?.textContent==='测试标题'&&$('[data-origin]')&&$('[data-folder]')");
        screen(532);
        js("navigateBack()");
        ok("hardware back restores file query","$('#findOutput').value==='sample.md'&&$('#resultOrder').value==='dir'");
        tap("[data-a='out:0']");
        tap("[data-origin]");
        ok("origin turn","current()===qa280.c&&$('.located').dataset.turn==='b'");
        js("results();qa280.fileQuery('sample.md')");
        tap("[data-a='out:0']");
        tap("[data-folder]");
        ok("project parent directory","$('#sheetTitle').textContent==='拾光手记'&&$('.desk').textContent.includes('sample.md')");
        js("results();qa280.fileQuery('不可读')");
        tap("[data-a='out:7']");
        ok("missing result retains both paths","$('.localPaths')?.open&&document.querySelectorAll('[data-path]').length===2");
        js("navigateBack();qa280.fileQuery('同名')");
        tap("#chooseFiles");
        tap("#chooseAll");
        ok("two selected","$('#fileCount').textContent==='已选 2 项'");
        screen(533);
        tap("#citeFiles");
        ok("both paths appended without send","input.value.startsWith('原来的草稿\\n')&&input.value.includes('/手记/同名.md')&&input.value.includes('/收件箱/同名.md')&&current().messages.length===2&&!current().pending");
        js("input.blur();results();qa280.fileQuery('')");
        waitMs(550);
        resize(320,540,125);
        ok("results fit narrow view","sheet.scrollWidth<=sheet.clientWidth+1&&$('#outputList').scrollWidth<=$('#outputList').clientWidth+1");
        screen(534);
        js("qa280.fileQuery('京都春日')");
        ok("find by source title","document.querySelectorAll('.outputLine').length===2");
        js("qa280.fileQuery('');$('#newResult').click()");
        ok("manual add revealed","$('#outPath').offsetWidth>0");
        js("$('#outPath').value='preview272/图 2.png';$('#addResult').requestSubmit()");
        t.check("new real file thumbnail","$('#imageResult img')?.naturalWidth>0",7500);
        js("navigateBack();qa280.fileQuery('图 2')");
        ok("manual reference listed once","document.querySelectorAll('.outputLine').length===1");
    }
    void readingCycles(int rounds)throws Exception{
        js("qa280.history();qa280.pages();current().older=null;state.reduceMotion=false");
        long begin=SystemClock.elapsedRealtime();
        long worst=0;
        for(int i=0;i<rounds;i++){
            long start=SystemClock.elapsedRealtime();
            String note="未发送的草稿 "+i+" 🍁";
            js("state.skin=['glass','codex','pixel','ink']["+i+"%4];state.mode="+(i%3==0?"'light'":"'dark'")+";theme();"+
              "input.value="+JSONObject.quote(note)+";input.oninput();go(201);input.value='另一段对话';input.oninput();go(42)");
            waitMs(650);
            tap("#threadDirectory");
            ok("index "+i,"$('#turnQuery')&&input.value==="+JSONObject.quote(note));
            int pick=(i*37)%363+1;
            String word=pick==1?"帮我整理":pick==3?"页面标题":"第 "+(pick+1)+" 个问题";
            js("qa280.filter("+JSONObject.quote(word)+")");
            waitMs(750);
            tap("[data-result='0']");
            ok("turn "+i,"$('.located')?.dataset.turn==='r"+pick+"'&&!body.classList.contains('open')");
            waitMs(800);
            if(i%3==0){
                js("settings()");
                tap("[data-size='"+(i%2==0?20:16)+"']");
                tap(".sheetClose");
            }else if(i%3==1){
                tap("header [data-a=menu]");tap("aside [data-a=search]");
                ok("search "+i,"$('#needle')");
                js("$('#needle').blur();closePanel()");
            }else{
                js("results()");
                tap("[data-type=doc]");
                js("closePanel()");
            }
            waitMs(720);
            js("go(201)");
            ok("other draft "+i,"input.value==='另一段对话'&&!body.classList.contains('open')");
            js("go(42)");
            waitMs(630);
            ok("draft and 365 turns "+i,"document.querySelectorAll('.turn').length===365&&input.value==="+JSONObject.quote(note)+"&&!errors271.length&&!calls.size");
            if(!t.w.hasWindowFocus())throw new AssertionError("focus lost");
            long elapsed=SystemClock.elapsedRealtime()-start;
            worst=Math.max(worst,elapsed);
            if(i%5==0||i+1==rounds){
                android.os.Debug.MemoryInfo info=new android.os.Debug.MemoryInfo();
                android.os.Debug.getMemoryInfo(info);
                int heat=host.getSystemService(android.os.PowerManager.class).getCurrentThermalStatus();
                t.log.append("\ncycle="+(i+1)+" processPssKiB="+info.getTotalPss()+" thermal="+heat+" dom="+js("document.querySelectorAll('*').length")+" loopMs="+elapsed);
                if(heat>=android.os.PowerManager.THERMAL_STATUS_SEVERE)throw new AssertionError("thermal stop");
            }
            // Leave real reading time between interactions, including idle frames,
            // title animations, keyboard teardown and delayed lifecycle callbacks.
            if(elapsed<12000)waitMs(12000-elapsed);
        }
        t.log.append("\nPASS reading cycles="+rounds+" elapsedMs="+(SystemClock.elapsedRealtime()-begin)+" slowestLoopMs="+worst);
    }
    void undoClear()throws Exception{
        js("qa280.drafts();state.mode='dark';theme();go(42);window.note330='一条很长的草稿🍁\\n雨后散步，先去河边看清晨的第一缕阳光。';"+
           "window.type330=v=>{input.value=v;input.oninput()};window.erase330=()=>{input.value='';input.dispatchEvent(new InputEvent('input',{bubbles:true,inputType:'deleteContentBackward'}))};"+
           "type330(note330);window.natural330=[];input.addEventListener('input',e=>natural330.push(e.inputType));input.focus();input.select()");
        waitMs(550);
        t.runOnMainSync(()->{
            t.w.dispatchKeyEvent(new android.view.KeyEvent(0,android.view.KeyEvent.KEYCODE_DEL));
            t.w.dispatchKeyEvent(new android.view.KeyEvent(1,android.view.KeyEvent.KEYCODE_DEL));
        });
        waitMs(450);
        t.log.append("\nbulk delete "+js("natural330"));
        ok("Android delete offers undo","input.value===''&&current().draft===''&&!$('#undoClear').hidden&&$('#expandDraft').hidden");
        ok("removed text not in workspace","!JSON.stringify(state).includes('一条很长的草稿')&&!$('#send').classList.contains('active')");
        ok("clear target avoids model and send","$('#undoClear').getBoundingClientRect().bottom<=$('#composerBar').getBoundingClientRect().top+1");
        screen(850);
        tap("#undoClear");
        ok("tap restores and focuses","input.value===note330&&current().draft===note330&&document.activeElement===input&&input.selectionStart===note330.length&&!erasedDraft&&$('#undoClear').hidden");
        js("input.blur();erase330();type330('新文字');undoErasure()");
        ok("new input wins","input.value==='新文字'&&!erasedDraft");
        js("erase330();go(201);undoErasure()");
        ok("no transfer","!erasedDraft&&input.value!==note330&&input.value!=='新文字'&&qa280.c.draft===''");
        js("go(null);type330(note330);erase330();undoErasure()");
        ok("home draft without chat","!current()&&proj().homeDraft===note330&&qa280.c.draft===''");
        js("input.blur();type330('')");
        ok("programmatic clear never arms","!erasedDraft&&$('#undoClear').hidden");
        js("type330('🍁');erase330();proj().homeDraft='其他窗口更新';undoErasure()");
        ok("owner changed out of band","!input.value&&!erasedDraft&&proj().homeDraft==='其他窗口更新'");
        js("go(42);type330(note330);erase330()");
        ok("temporary only","!!erasedDraft");
        waitMs(15300);
        ok("expires with field empty","!input.value&&!erasedDraft&&$('#undoClear').hidden");
    }
    void recent()throws Exception{
        js("qa280.history();state.skin='glass';state.mode='dark';state.reduceMotion=true;theme();"+
           "window.visits330=proj().chats.map(c=>c.id).join();window.first330=proj().chats[1];first330.draft='不要在列表里显示的草稿';"+
           "proj().chats[2].archived=true;proj().chats[3].title='<img src=x>宽度测试'.repeat(9);"+
           "proj().chats[4].dot=true;proj().chats[5].running=true;go(42);sc.scrollTop=6300;go(201);go(42)");
        waitMs(520);
        org.json.JSONArray point=new org.json.JSONArray(js("(()=>{const r=$('nav [data-a=home]').getBoundingClientRect();return [r.x+r.width/2,r.y+r.height/2]})()"));
        int x=Math.round((float)point.getDouble(0)*density),y=Math.round((float)point.getDouble(1)*density);
        long t0=SystemClock.uptimeMillis();
        t.touch(t0,0,x,y);waitMs(715);t.touch(t0,1,x,y);waitMs(430);
        ok("hold exposes recent without going home","current()===qa280.c&&body.classList.contains('modal')&&$('#recentList')");
        ok("actual order, hidden archive and escaped title","$('#recentList [data-visit]').textContent.includes(first330.title)&&!$('#recentList').textContent.includes('窗边的光')&&!$('#recentList img')&&$('#recentList').textContent.includes('<img src=x>')");
        ok("private draft withheld","!$('#recentList').textContent.includes(first330.draft)&&$('#recentList').textContent.includes('有草稿')&&$('#recentList').textContent.includes('执行中')&&$('#recentList').textContent.includes('有新回复')");
        screen(860);
        tap("#recentList [data-visit='0']");
        ok("visit same project","current()===first330&&input.value===first330.draft&&proj().chats.map(c=>c.id).join()===visits330");
        tap("nav [data-a=projects]");
        tap("#catalog [data-a=recentChats]");
        ok("projects entry","$('#recentList [data-visit]').textContent.includes(first330.title)");
        tap("#recentList [data-visit='1']");
        ok("return position and draft","current()===qa280.c&&Math.abs(sc.scrollTop-6300)<2&&input.value===qa280.c.draft");
        js("window.peer330={id:201,title:'跨项目切换',draft:'另一个项目的草稿',loaded:true,messages:[]};window.other330={name:'花市速写',chats:[peer330],cwd:'/projects/flowers'};state.projects.push(other330);state.pid=state.projects.indexOf(other330);go(201);state.pid=state.projects.indexOf(qa280.p);go(42);recentChats()");
        ok("cross project order","$('#recentList [data-visit]').textContent.includes('花市速写')");
        tap("#recentList [data-visit='0']");
        ok("same local ID in different project","current()===peer330&&proj()===other330&&input.value===peer330.draft&&first330.draft!==peer330.draft");
        js("recentChats();qa280.c.archived=true;$('#recentList [data-visit]').click()");
        ok("stale target ignored","current()===peer330&&!$('#recentList').textContent.includes(qa280.c.title)");
        js("closePanel();qa280.c.archived=false;state.mode='light';theme();projects()");
        resize(320,540,125);
        ok("narrow project header","$('#catalog .bar').scrollWidth<=$('#catalog .bar').clientWidth+1");
        tap("#catalog [data-a=recentChats]");
        ok("narrow recent list","sheet.scrollWidth<=sheet.clientWidth+1&&$('#recentList .indexRow').offsetHeight>=48");
        js("window.sheetHit330=()=>{const r=sheet.getBoundingClientRect();let covered=0;"+
           "for(const node of document.querySelectorAll('#app footer button,#input,#app header button')){const b=node.getBoundingClientRect(),x=b.x+b.width/2,y=b.y+b.height/2;"+
           "if(!b.width||!b.height||x<r.left+16||x>r.right-16||y<r.top+18||y>r.bottom-18)continue;"+
           "if(!sheet.contains(document.elementFromPoint(x,y)))return -1;covered++}return covered}");
        ok("projects overlay owns hit targets","sheetHit330()>0");
        t.log.append("\nblocked project controls "+js("sheetHit330()"));
        screen(861);
        js("closePanel()");
        tap("nav [data-a=home]");
        ok("tap home unchanged","!current()&&!state.hub&&!state.browse&&!body.classList.contains('modal')");
        js("recentChats()");
        ok("home overlay owns hit targets","sheetHit330()>0");
        js("closePanel();showHub();settings()");
        ok("tool overlay owns hit targets","body.classList.contains('hub')&&sheetHit330()>0");
        screen(862);
        js("closePanel();state.pid=state.projects.indexOf(qa280.p);go(42);recentChats()");
        ok("chat overlay owns hit targets","current()===qa280.c&&sheetHit330()>0");
    }
    void drafts()throws Exception{
        js("qa280.drafts()");
        tap("header [data-a=menu]");
        ok("five drafts including attachment","$('aside [data-a=draftDesk] .prefValue').textContent==='5'");
        tap("aside [data-a=draftDesk]");
        ok("archive and home markers","document.querySelectorAll('[data-draft]').length===5&&$('#draftList').textContent.includes('已归档')");
        screen(540);
        tap("[data-drafts=files]");
        ok("attachment only","document.querySelectorAll('[data-draft]').length===1&&$('#draftList').textContent.includes('参考手稿.md')");
        tap("[data-draft='0']");
        ok("correct attachment preserved","current().id===201&&current().files.length===1&&input.value===''");
        js("draftDesk();$('#draftSearch').value='第一班车';$('#draftSearch').dispatchEvent(new Event('input'))");
        tap("[data-draft='0']");
        ok("other project home","state.pid===0&&!current()&&input.value==='清晨的第一班车'");
        js("draftDesk();$('#draftSearch').value='咖啡店';$('#draftSearch').dispatchEvent(new Event('input'))");
        tap("[data-draft='0']");
        ok("target existing chat","current()===qa280.c&&input.value.includes('咖啡店')&&!$('#expandDraft').hidden");
        tap("#expandDraft");
        ok("expand button opens editor","$('#largeDraft')?.value===input.value");
        waitMs(620);
        js("window.first280=input.value;qa280.edit(input.value+'\\n\\n请把步行时间控制在两小时以内。')");
        ok("unsent live draft","current().draft===input.value&&input.value.endsWith('以内。')&&!current().pending");
        screen(541);
        tap("#restoreDraft");
        ok("undo to original","input.value===first280&&$('#restoreDraft').textContent==='重做'");
        tap("#restoreDraft");
        ok("redo edit","input.value.endsWith('以内。')");
        tap("#finishDraft");
        ok("close never submits","!body.classList.contains('open')&&current().messages.length===2&&!current().pending");
        js("go(null);attachments()");
        tap("[data-a=draftEditor]:not(#expandDraft)");
        ok("start editor from tools","$('#largeDraft').value==='不要覆盖行程'");
        js("window.keepSave=save;save=()=>false;qa280.edit('暂存异常模拟');navigateBack()");
        ok("storage failure protected","body.classList.contains('modal')&&$('#draftInfo').textContent.includes('未保存')&&input.value==='暂存异常模拟'");
        js("save=keepSave;navigateBack()");
        ok("storage recovery","!body.classList.contains('modal')&&proj().homeDraft==='暂存异常模拟'");
        js("go(42)");
        ok("separate unsent draft untouched","input.value.endsWith('以内。')");
        js("draftEditor();save=()=>false;qa280.edit('持续失败也能退出');navigateBack()");
        ok("persistent failure has exit","!$('#draftWarning').hidden&&$('#leaveUnsaved').textContent==='仅留在输入框'");
        tap("#leaveUnsaved");
        ok("in memory with no send","!body.classList.contains('modal')&&input.value==='持续失败也能退出'&&current().draft===input.value&&!current().pending");
        js("save=keepSave;draftEditor();input.value=current().draft='其他途径更新';qa280.edit('可能冲突的文字');navigateBack()");
        ok("conflict protected","body.classList.contains('modal')&&!$('#draftWarning').hidden&&$('#leaveUnsaved').textContent==='放弃这次修改'");
        tap("#leaveUnsaved");
        ok("second explicit tap required","$('#leaveUnsaved').textContent==='确认放弃'&&body.classList.contains('modal')");
        tap("#leaveUnsaved");
        ok("external draft never overwritten","!body.classList.contains('modal')&&input.value==='其他途径更新'&&current().draft===input.value");
    }
    void persist()throws Exception{
        android.content.SharedPreferences store=host.getSharedPreferences("workspace",0);
        String old=store.getString("state",null);
        try{
            js("qa280.newState("+JSONObject.quote(t.cwd)+")");
            js("input.value='编辑正文\\n🍁';input.oninput()");
            tap("#expandDraft");
            js("qa280.edit('从全屏编辑器恢复🍁\\n'+('行程清单。'.repeat(2200)))");
            ok("saved as typed","JSON.parse(readState()).projects[0].chats[0].draft===input.value&&input.value.length>11000");
            js("location.reload()");
            waitMs(1000);
            t.check("editor draft survived reload","window.reconnect&&!connecting&&service&&input.value.startsWith('从全屏编辑器恢复🍁')&&input.value.endsWith('行程清单。')&&current().draft===input.value",25000);
            js("window.errors271=[];draftDesk()");
            ok("workspace after reload","$('#draftList').textContent.includes('从全屏编辑器恢复')&&document.querySelectorAll('[data-draft]').length===1");
            js("save=()=>true;reconnect=()=>{};closePanel()");
        }finally{
            if(!host.workspace.write(old))throw new AssertionError("QA restore");
        }
    }
    void recoverRenderer()throws Exception{
        android.content.SharedPreferences store=host.getSharedPreferences("workspace",0);
        String old=store.getString("state",null);
        try{
            js("qa280.newState("+JSONObject.quote(t.cwd)+");input.value='测试草稿 · 进程恢复🍁';input.oninput();state.mode='light';state.readSize=18;save()");
            for(int i=1;i<=3;i++){
                android.webkit.WebView before=t.w;
                String oldPage=js("pageId");
                if(i==2){
                    t.runOnMainSync(()->Viewer.diagram(host,"graph LR\nA-->B"));
                    waitMs(900);
                    if(host.sheet==null||!host.sheet.isShowing())throw new AssertionError("diagram not visible");
                }
                boolean[] stopped={false};
                t.runOnMainSync(()->{
                    android.webkit.WebViewRenderProcess process=before.getWebViewRenderProcess();
                    stopped[0]=process!=null&&process.terminate();
                });
                if(!stopped[0])throw new AssertionError("QA renderer unavailable");
                if(i==3){
                    waitMs(1400);
                    if(host.hasPage()||host.sheet==null||!host.sheet.isShowing())throw new AssertionError("missing retry UI");
                    t.runOnMainSync(()->{
                        java.util.ArrayList<android.view.View> hits=new java.util.ArrayList<>();
                        host.sheet.getWindow().getDecorView().findViewsWithText(hits,"重新加载",android.view.View.FIND_VIEWS_WITH_TEXT);
                        for(android.view.View hit:hits)if(hit instanceof android.widget.Button){hit.performClick();break;}
                    });
                    t.log.append("\nPASS repeated recovery needs explicit retry");
                }
                long until=SystemClock.elapsedRealtime()+15000;
                while((host.page==before||!host.hasPage())&&SystemClock.elapsedRealtime()<until)waitMs(100);
                if(host.page==before||!host.hasPage())throw new AssertionError("not recreated");
                t.w=host.page;
                t.check("fresh workspace "+i,"window.reconnect&&replyPort!==null&&pageId!=="+oldPage+"&&service&&!connecting&&input.value==='测试草稿 · 进程恢复🍁'&&input.value===current().draft&&body.dataset.skin==='glass'&&body.dataset.mode==='light'&&body.dataset.readSize==='18'",20000);
                ok("no automatic submission "+i,"!current().pending&&!current().running&&!current().remote&&current().messages.length===0");
                js("window.errors271=[]");
            }
            js("save=()=>true;reconnect=()=>{}");
        }finally{
            if(!host.workspace.write(old))throw new AssertionError("QA restore");
        }
    }
    void readingMode()throws Exception{
        js("state.skin='glass';theme();qa280.history(42);sc.scrollTop=950;updateJump()");
        double start=Double.parseDouble(js("sc.scrollTop"));
        // The glass tray overlays a full-height scroller. Measure what the
        // reader can actually see, excluding the tray even when it floats.
        js("window.readableHeight=()=>{const r=sc.getBoundingClientRect(),f=$('footer');return (f.offsetHeight?Math.min(r.bottom,f.getBoundingClientRect().top):r.bottom)-r.top}");
        double before=Double.parseDouble(js("readableHeight()"));
        tap("#threadMore");
        screen(550);
        tap("[data-a=focusRead]");
        t.log.append("\nvisible height "+before+" -> "+js("readableHeight()"));
        ok("reading mode gives more space","body.classList.contains('focusRead')&&!$('footer').offsetHeight&&readableHeight()>"+(before+80));
        ok("reading position retained","Math.abs(sc.scrollTop-"+start+")<3&&$('#readerEnd').offsetWidth>0");
        screen(551);
        tap("#threadDirectory");
        ok("directory in focus","$('#turnList')&&document.querySelectorAll('[data-result]').length===42");
        js("navigateBack()");
        ok("panel back stays focused","body.classList.contains('focusRead')&&!body.classList.contains('open')");
        tap("#readerEnd");
        ok("focus jump latest","atEnd()");
        js("navigateBack()");
        ok("back returns to composer","!body.classList.contains('focusRead')&&$('footer').offsetHeight>0&&input.value===current().draft&&atEnd()");
        js("focusReading(true);go(201)");
        ok("focus isolated","!body.classList.contains('focusRead')&&$('footer').offsetHeight>0");
        js("go(42);focusReading(true);appendText('引用测试');input.blur()");
        ok("quote reveals draft","!body.classList.contains('focusRead')&&input.value.endsWith('引用测试')");
        js("preferences()");screen(552);
        resize(320,540,125);
        ok("settings narrow fit","sheet.scrollWidth<=sheet.clientWidth+1");
        js("morePanel()");
        ok("shortcuts narrow fit","sheet.scrollWidth<=sheet.clientWidth+1&&$('.shortcutGrid').scrollWidth<=$('.shortcutGrid').clientWidth+1");
        screen(553);
        js("closePanel();go(42);state.mode='light';theme();sc.scrollTop=240");
        waitMs(580);
        double narrow=Double.parseDouble(js("readableHeight()"));
        js("focusReading(true)");
        ok("small reading space","readableHeight()>"+narrow+"&&$('#leaveReading').offsetWidth>=40");
        tap("#leaveReading");
        ok("close focus directly","!body.classList.contains('focusRead')");
    }
    void pullDrawer()throws Exception{
        js("state.skin='glass';theme();go(42)");
        waitMs(550);
        long start=SystemClock.uptimeMillis();
        int x=(int)(25*density),y=(int)(390*density);
        int width=Integer.parseInt(js("Math.round(aside.getBoundingClientRect().width*devicePixelRatio)"));
        t.touch(start,0,x,y);
        double old=0;int step=0;
        for(int pct:new int[]{24,50,77,96}){
            for(int j=-2;j<=0;j++){
                t.touch(start,2,x+width*(pct+j)/100,y);
                waitMs(38);
            }
            waitMs(240);
            double opacity=Double.parseDouble(js("parseFloat(getComputedStyle(aside).opacity)"));
            if(opacity<=old||Math.abs(opacity-pct*pct*(300-2*pct)/1000000.0)>.055)
                throw new AssertionError("unexpected opacity "+pct+" "+opacity);
            old=opacity;
            ok("gradient edge "+pct,"body.classList.contains('sliding')&&getComputedStyle(aside).maskImage.includes('gradient')");
            t.log.append("\nprogress="+pct+" opacity="+opacity);
            screen(560+step++);
        }
        t.touch(start,2,x+width/4,y);
        waitMs(200);
        ok("reverse drag","parseFloat(getComputedStyle(aside).opacity)<.3&&slide.active");
        t.touch(start,3,x+width/4,y);
        waitMs(480);
        ok("cancel from closed","!slide&&!body.classList.contains('open')&&getComputedStyle(aside).visibility==='hidden'");
    }
    void split()throws Exception{
        js("state.skin='glass';theme();qa280.history(25)");
        int full=t.w.getHeight();
        try{
            t.runOnMainSync(()->host.startActivity(new android.content.Intent(host,SplitPeer.class)
              .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK|android.content.Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT|android.content.Intent.FLAG_ACTIVITY_MULTIPLE_TASK)));
            for(int n=0;n<100&&!host.isInMultiWindowMode();n++)waitMs(220);
            waitMs(1450);
            if(!host.isInMultiWindowMode()||!SplitPeer.visible)throw new AssertionError("split unavailable");
            if(!t.w.hasWindowFocus()){
                int[] xy=new int[2];t.runOnMainSync(()->t.w.getLocationOnScreen(xy));
                long start=SystemClock.uptimeMillis();
                for(int action:new int[]{0,1}){
                    if(!host.isInMultiWindowMode()||!SplitPeer.visible)throw new AssertionError("screen changed");
                    android.view.MotionEvent ev=android.view.MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,xy[0]+42,xy[1]+t.w.getHeight()/2,0);
                    ev.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
                    try{t.getUiAutomation().injectInputEvent(ev,true);}finally{ev.recycle();}
                }
                waitMs(600);
            }
            if(!t.w.hasWindowFocus())throw new AssertionError("missing split focus");
            t.log.append("\nPASS system split "+js("[innerWidth,innerHeight,getComputedStyle(aside).borderRadius,smoothScreen]"));
            if("komodo".equals(android.os.Build.DEVICE)){
                android.graphics.Rect window=host.getWindowManager().getCurrentWindowMetrics().getBounds();
                boolean top=window.top==0;
                if(window.width()==host.getWindowManager().getMaximumWindowMetrics().getBounds().width()){
                    ok("split divider is circular","smoothScreen==="+(top?3:12)+"&&"+
                       "parseFloat(getComputedStyle(aside).borderTopLeftRadius)"+(top?">":"<")+"parseFloat(getComputedStyle(aside).borderBottomLeftRadius)");
                }
            }
            tap("#threadMore");
            tap("[data-a=focusRead]");
            ok("split reading maximized","body.classList.contains('focusRead')&&sc.clientHeight>=innerHeight*.68");
            screen(570);
            tap("#threadDirectory");
            ok("split directory","sheet.scrollWidth<=sheet.clientWidth+1&&$('#turnList')");
            screen(571);
            js("navigateBack();navigateBack();input.value='分屏时也能编辑。\\n第二行';input.oninput()");
            tap("#expandDraft");
            ok("split draft editor","$('#largeDraft')&&$('#largeDraft').value===input.value");
            t.tapControl("#largeDraft");
            waitMs(1200);
            t.log.append("\nsplit text "+js("[body.classList.contains('ime'),innerHeight,getComputedStyle(body).getPropertyValue('--bot'),$('#largeDraft').clientHeight]"));
            ok("visible editor above keyboard","document.activeElement===$('#largeDraft')&&$('#largeDraft').getBoundingClientRect().top<innerHeight-parseFloat(getComputedStyle(body).getPropertyValue('--bot'))&&sheet.scrollWidth<=sheet.clientWidth+1");
            js("qa280.edit('分屏后的草稿🍁');$('#largeDraft').blur()");
            waitMs(850);
            tap("#finishDraft");
            ok("split edit applied","input.value==='分屏后的草稿🍁'&&!body.classList.contains('modal')");
        }finally{t.runOnMainSync(SplitPeer::leave);}
        waitMs(2000);
        t.check("split to full preserves text","input.value==='分屏后的草稿🍁'&&innerHeight*devicePixelRatio>"+(full-15),5000);
        if("komodo".equals(android.os.Build.DEVICE))ok("restore four screen corners","smoothScreen===15");
    }
    void benchmark()throws Exception{
        js("qa280.history();current().older=null;state.reduceMotion=true;theme();sc.scrollTop=1200;window.samples280={}");
        for(int i=0;i<16;i++){
            String info=js("(()=>{const record=(name,fn)=>{const t=performance.now();fn();void flow.offsetHeight;(samples280[name]??=[]).push(+((performance.now()-t).toFixed(1)))};"+
                "record('switch',()=>{go(201);go(42)});record('same',()=>paint(current()));"+
                "record('insert',()=>{const c=current();c.messages.unshift({id:'insert"+i+"',status:'completed',q:'如何写出更好的游记？',a:'先记录一处细节。'});paint(c)});"+
                "record('index',()=>{turnDirectory();qa280.filter('树影');void sheet.offsetHeight;closePanel()});return document.querySelectorAll('.turn').length;})()");
            if(!Integer.toString(366+i).equals(info))throw new AssertionError("timing fixture "+info);
            waitMs(780);
        }
        t.log.append("\nJS ms 365+ turns "+js("Object.fromEntries(Object.entries(samples280).map(([name,a])=>[name,[...a].sort((a,b)=>a-b)]))"));
        ok("stable re-entry","!current().pending&&current().messages.length===381&&document.querySelectorAll('.turn').length===381&&input.value.includes('清单')");
        android.content.SharedPreferences store=host.getSharedPreferences("workspace",0);
        String old=store.getString("state",null);
        try{
            js("qa280.newState("+JSONObject.quote(t.cwd)+");window.editDurations=[];proj().outputs=Array.from({length:750},(_,i)=>({path:'目录/一个文件'+i+'.txt',remote:'QA',turn:'item'+i}));proj().chats.push(...Array.from({length:350},(_,i)=>({id:i,draft:'',title:'备忘录'+i,messages:[]})));save()");
            for(int i=0;i<60;i++){
                js("(()=>{const t=performance.now();input.value+='测试';input.oninput();void input.offsetHeight;editDurations.push(+(performance.now()-t).toFixed(1))})()");
                waitMs(108);
            }
            t.log.append("\nJS draft ms sorted "+js("editDurations.sort((a,b)=>a-b)"));
            ok("edits durable","JSON.parse(readState()).projects[0].chats[0].draft===input.value&&input.value.endsWith('测试'.repeat(60))");
        }finally{
            js("save=()=>true;reconnect=()=>{}");
            if(!host.workspace.write(old))throw new AssertionError("QA restore");
        }
    }
    void timeline()throws Exception{
        js("qa280.history();window.oldRow=$('[data-turn=r9]');oldRow.querySelector('details').open=true;oldRow.querySelector('[data-code=wrap]').click();oldRow.querySelector('[data-code=fold]').click();paint(current())");
        ok("stable markup retained","oldRow===$('[data-turn=r9]')&&oldRow.querySelector('.snippet pre').hidden");
        js("window.testTurn=(id,status='completed')=>({id,q:'位置 '+id,a:'这一轮 '+id,steps:['新增步骤'],status});"+
         "qa280.c.messages.unshift(testTurn('new0'),testTurn('new1'));qa280.c.messages.push(testTurn('tail','inProgress'));qa280.c.running=true;delete qa280.c.older;paint(current())");
        ok("prepend and append together","oldRow===$('[data-turn=r9]')&&oldRow.dataset.index==='11'&&oldRow.querySelector('[data-a=\"message\"]')&&oldRow.querySelector('details').open&&oldRow.querySelector('.snippet pre').hidden&&!$('[data-a=history]')&&flow.lastElementChild.dataset.turn==='tail'");
        js("qa280.c.messages[11].a+='\\n\\n问答变更';qa280.c.messages[11].steps=['原地修改'];qa280.c.stars.push('r9');qa280.c.messages.at(-1).a+='新内容';paint(current());window.rowNow=$('[data-turn=r9]')");
        ok("streaming and historical updates coexist","rowNow!==oldRow&&rowNow.textContent.includes('原地修改')&&rowNow.textContent.includes('已收藏')&&rowNow.querySelector('.snippet pre.wrapped').hidden&&flow.lastElementChild.textContent.includes('新内容')");
        js("rowNow.querySelector('[data-a=\"message\"]').click()");
        ok("row action follows identity","selectedReply.m.id==='r9'&&selectedReply.i===11");
        js("closePanel();qa280.c.older='page';qa280.c.messages.splice(4,1);paint(current())");
        ok("deletion rebuild preserves reading","$('[data-a=history]')&&$('[data-turn=r9]').dataset.index==='10'&&$('[data-turn=r9] .snippet pre').hidden");
        js("qa280.c.approval={command:'仅测试',token:'qa'};paint(current())");
        ok("approval remains visible","$('.approval')?.textContent.includes('仅测试')");
        js("delete qa280.c.approval;qa280.c.readError='测试异常';paint(current())");
        ok("approval cleared on error","!$('.approval')&&flow.lastElementChild.textContent.includes('测试异常')");
        js("qa280.c.readError='';qa280.c.running=false;qa280.c.messages.at(-1).status='completed';paint(current())");
        ok("completed restored","flow.lastElementChild.querySelector('.replyTools')&&mountedTurns.nodes.length===367");
        js("window.priorPage=flow;go(201);priorPage.querySelector('button').focus()");
        ok("parked page cannot receive focus","priorPage.getAttribute('aria-hidden')==='true'&&!priorPage.contains(document.activeElement)&&getComputedStyle(priorPage).contentVisibility==='hidden'");
        js("qa280.c.messages[0].a='返回之前更新';go(42);sc.scrollTop=345");
        ok("quick return revalidates content","flow===priorPage&&!flow.hasAttribute('aria-hidden')&&flow.querySelector('.reply').textContent.includes('返回之前更新')&&flow.querySelector('[data-turn=r9] .snippet pre').hidden");
        ok("new mount","mountedTurns.chat===current()&&document.querySelectorAll('.turn').length===367");
        js("projects()");
        ok("inert parked page","$('#stage').inert&&getComputedStyle($('#stage')).contentVisibility==='hidden'&&!current()&&!mountedTurns");
        js("qa280.c.messages[1].a='后台编辑';go(42)");
        ok("tab return","!$('#stage').inert&&flow===priorPage&&flow.textContent.includes('后台编辑')&&Math.abs(sc.scrollTop-345)<2");
        js("projects();forgetTimeline()");
        ok("expired while away","!recentTimeline&&!$('#stage').inert&&!flow.childElementCount");
        js("go(42);projects();go(201)");
        ok("switch while parked","current().id===201&&!$('#stage').inert&&!flow.querySelector('[data-turn=r9]')");
    }
    void streaming()throws Exception{
        js("qa280.streamFixture()");
        waitMs(350);
        js("window.br=stream330;window.old330=flow.querySelector('[data-turn=r20]');window.origin330=sc.scrollTop;window.left330=br.left();window.oldRows=mountedTurns.rows;"+
            "br.row().querySelector('details').open=true;br.send({steps:['已准备好']});");
        ok("same count step update","br.row().querySelector('details').open&&br.row().textContent.includes('已准备好')&&!br.row().textContent.includes('正在准备')");
        ok("untouched history","oldRows===mountedTurns.rows&&old330===flow.querySelector('[data-turn=r20]')&&Math.abs(origin330-sc.scrollTop)<2");
        js("window.stepRow=br.row();br.send({usage:{context:4,window:10}})");
        ok("usage without redraw","stepRow===br.row()&&$('#meter').textContent.includes('40%')");
        js("br.send({error:'正在重试'})");
        ok("error without text change","br.row().textContent.includes('正在重试')&&!hasNewAnswer");
        js("br.select(old330.querySelector('.reply'));window.selected330=String(getSelection());br.send({a:'第一段更新',error:''})");
        ok("selection in earlier row remains","!pendingPaint&&selected330.length>0&&String(getSelection())===selected330&&br.row().textContent.includes('第一段更新')");
        t.log.append("\narrival "+js("[hasNewAnswer,!!$('#jump.newAnswer'),left330,br.left(),origin330,sc.scrollTop,$('#meter').offsetWidth]"));
        ok("arrival indicator stays in place","hasNewAnswer&&$('#jump.newAnswer')&&Math.abs(br.left()-left330)<1&&Math.abs(origin330-sc.scrollTop)<2");
        js("getSelection().removeAllRanges()");
        screen(840);
        js("br.select(br.row().querySelector('.reply'));br.send({a:'第二段更新'});br.send({a:'第三段更新'})");
        ok("active selection held","pendingPaint===current()&&String(getSelection())==='第一段更新'&&br.row().textContent.includes('第一段更新')");
        js("getSelection().removeAllRanges()");
        ok("selection release coalesces without poll","!pendingPaint&&br.row().textContent.includes('第三段更新')");
        js("focusReading(true)");
        ok("focus cue","$('#readerEnd.newAnswer')?.offsetWidth>0");
        tap("#readerEnd");
        ok("follow latest resets both cues","atEnd()&&!hasNewAnswer&&!$('.newAnswer')");
        js("focusReading(false);toEnd();br.send({a:'第三段更新，加一行。'})");
        ok("end follows stream","atEnd()&&!hasNewAnswer");
        js("sc.scrollTop=4500;br.select(br.row().querySelector('.reply'));br.send({a:'审批不能被选区阻挡',approval:{command:'模拟操作',token:'mock'}})");
        ok("approval bypasses selection","!pendingPaint&&$('.approval')?.textContent.includes('模拟操作')");
        js("getSelection().removeAllRanges();br.send({approval:null});br.send({a:'新的答复'});");
        ok("approval clears and index rebuilds","!$('.approval')&&mountedTurns.chat===br.c&&br.row().textContent.includes('新的答复')");
        js("turnDirectory();qa280.filter('新的答复');$('#turnList [data-result]').click();br.send({a:'新的答复，新的答复'})");
        ok("search survives live updates","$('#findCount').textContent==='1 / 2'&&CSS.highlights.get('found-text').values().next().value.startContainer.isConnected");
        js("endFinding(true);br.select(br.row().querySelector('.reply'));br.send({a:'另一轮刷新'});go(201);getSelection().removeAllRanges();br.send({a:'后台更新'})");
        ok("background cannot repaint foreground","current().id===201&&!pendingPaint&&!flow.textContent.includes('后台更新')&&!hasNewAnswer");
        js("go(42);sc.scrollTop=4500");
        ok("latest recovered on return","br.row().textContent.includes('后台更新')&&input.value===qa280.c.draft");
        js("window.tail330=br.row();window.noteNode330=tail330.querySelector('.reply p').firstChild;window.operations330=tail330.querySelector('details');textRuns(tail330);br.send({a:'后台更新又一行'})");
        ok("plain paragraph and index","br.row()===tail330&&noteNode330===br.row().querySelector('.reply p').firstChild&&noteNode330.data==='后台更新又一行'&&renderedExcerpt(tail330,'又一行')");
        js("br.send({a:'**加粗** 与 $x^2$\\n\\n~~~js\\nconst value = 9;\\n~~~'})");
        ok("new formatting and math","br.row().querySelector('strong')?.textContent==='加粗'&&br.row().querySelector('.katex')&&br.row().querySelector('.snippet pre')&&br.row().querySelector('details')===operations330");
        js("setCodeFold(br.row().querySelector('.snippet pre'),true);br.send({a:br.c.messages.at(-1).a+'\\n\\n后续'})");
        ok("fold survives answer patch","br.row().querySelector('.snippet pre').hidden&&br.row().querySelectorAll('.katex').length===1");
        js("br.send({a:'<img src=x onerror=alert(1)> & 🍁'});");
        ok("escaping preserved","!br.row().querySelector('img')&&br.row().textContent.includes('<img src=x onerror=alert(1)> & 🍁')");
        js("window.slow330=[];window.fast330=[]");
        for(int round=0;round<12;round++){
            js("for(let i=0;i<8;i++){let fast=(i+"+round+")%2===0;(fast?fast330:slow330).push(br.time(fast,"+round+"*8+i))}");
            waitMs(160);
        }
        t.log.append("\nstreaming ms "+js("[slow330,fast330].map(a=>a.slice(4).sort((a,b)=>a-b).map(x=>+x.toFixed(2)))"));
        js("br.c.messages[3].a='前面一起改';br.c.messages.unshift({id:'earlier',a:'最早一轮'});br.send({a:'稍后答复'})");
        ok("prepend forces full reconciliation","flow.querySelector('[data-turn=r3]').textContent.includes('前面一起改')&&br.row().textContent.includes('稍后答复')&&mountedTurns.nodes.length===366");
        js("br.send({status:'completed',a:'结束'})");
        ok("completion unlocks controls","!br.c.running&&$('#send').dataset.a==='send'&&br.row().querySelector('.replyTools')&&input.value===qa280.c.draft");
    }
    void anchor()throws Exception{
        js("qa280.history();state.skin='glass';state.reduceMotion=true;theme();go(42);qa280.pages();"+
           "window.spot=id=>flow.querySelector('[data-turn='+id+']').getBoundingClientRect().top-sc.getBoundingClientRect().top;"+
           "window.place=(id,y=95)=>{sc.scrollTop+=spot(id)-y};"+
           "window.grow=i=>qa280.c.messages[i].a+='\\n\\n池塘边的花瓣。'.repeat(11);"+
           "window.here=id=>Math.abs(spot(id)-95)<2");
        waitMs(500);
        js("place('r184')");
        ok("reading in middle","here('r184')&&!atEnd()");
        js("grow(25);paint(current());");
        t.log.append("\nanchor after refresh "+js("spot('r184')"));
        ok("earlier reply grew","here('r184')");
        js("current().messages.unshift({id:'first',q:'最前面',a:'回复'});current().messages[30].a='';grow(358);paint(current())");
        ok("both sides changed","here('r184')");
        js("current().messages.splice(13,2);paint(current())");
        ok("history removed","here('r184')");
        js("go(201);grow(31);go(42)");
        ok("parked with live edit","here('r184')");
        js("projects();forgetTimeline();grow(37);go(42)");
        ok("cold return with edits","here('r184')");
        js("loadCurrent(true,true)");
        ok("one older page","current().older==='page2'&&!current().loading&&here('r184')");
        js("turnDirectory();$('#olderScan').click()");
        ok("all earlier pages","!current().older&&here('r184')");
        js("closePanel();window.fallback=spot('r185');grow(37);current().messages=current().messages.filter(m=>m.id!=='r184');paint(current())");
        ok("removed turn falls back to neighbour","Math.abs(spot('r185')-fallback)<2");
        js("toEnd();grow(10);paint(current());");
        ok("tail follows","atEnd()");
        js("place('r200');paint(current(),true)");
        ok("explicit send follows","atEnd()");
        js("place('r200');go(201);go(42)");
        ok("draft and position survived","here('r200')&&input.value===qa280.c.draft");
        js("window.pass330=()=>{const n=$('[data-turn=r55] .reply p').firstChild,r=new Range();r.setStart(n,2200);r.setEnd(n,2201);return r.getBoundingClientRect().top};"+
           "window.pin330=()=>{sc.scrollTop+=pass330()-(parseFloat(getComputedStyle(sc).scrollPaddingTop)+8)};"+
           "$('[data-turn=r55] details.long').open=true;pin330();window.textBefore330=pass330();settings()");
        tap("[data-size='20']");
        t.log.append("\nreflow before/after "+js("[textBefore330,pass330()]"));
        ok("same long paragraph within one line","Math.abs(pass330()-textBefore330)<42&&getComputedStyle($('[data-turn=r55] .reply')).fontSize==='20px'");
        tap("[data-size='15']");
        ok("smaller text stays close","Math.abs(pass330()-textBefore330)<54");
        js("closePanel();qa280.c.messages.find(m=>m.id==='r55').status='inProgress';qa280.c.running=true;paint(current());pin330();window.lineBefore330=pass330();"+
           "qa280.c.running=false;qa280.c.messages.find(m=>m.id==='r55').status='completed';paint(current())");
        t.log.append("\nfinished long answer "+js("[lineBefore330,pass330()]"));
        ok("completion doesn't fold under reader","$('[data-turn=r55] details.long').open&&Math.abs(pass330()-lineBefore330)<2");
        js("$('[data-turn=r55] details.long').open=false;go(201);go(42)");
        ok("explicit fold respected","!$('[data-turn=r55] details.long').open");
    }
    void journal()throws Exception{
        android.content.SharedPreferences store=host.getSharedPreferences("workspace",0);
        android.content.SharedPreferences edits=host.getSharedPreferences("draft-edits",0);
        String old=store.getString("state",null);
        try{
            js("qa280.newState("+JSONObject.quote(t.cwd)+");save();window.currentId=current().id;input.value='草稿守护 <项目> 🔎\\n一二三';input.oninput()");
            String patch=edits.getString("edit",null);
            long version=edits.getLong("generation",-1);
            if(patch==null||!patch.contains("草稿守护")||store.getString("state","").contains("草稿守护"))throw new AssertionError("draft state "+(patch!=null)+" "+store.getString("state","").contains("草稿守护")+" "+js("[pendingEdit,typeof PixelDevice.saveDraft,savedOwner===current()]"));
            t.log.append("\nPASS incremental storage used");
            ok("read after edit","JSON.parse(readState()).projects[0].chats[0].draft===input.value&&pendingEdit");
            WorkspaceStore reopened=new WorkspaceStore(host);
            if(!new JSONObject(reopened.read()).getJSONArray("projects").getJSONObject(0).getJSONArray("chats")
              .getJSONObject(0).getString("draft").equals("草稿守护 <项目> 🔎\n一二三"))
                throw new AssertionError("incomplete draft after reopen");
            t.log.append("\nPASS recovered from persisted edit");
            js("current().files=[{name:'附件变化',px:'PX-0000000000000000'}];input.oninput()");
            ok("attachment added in same edit","!pendingEdit&&JSON.parse(readState()).projects[0].chats[0].files[0].name==='附件变化'");
            js("current().files.length=0;input.oninput()");
            ok("in-place attachment removal durable","!pendingEdit&&JSON.parse(readState()).projects[0].chats[0].files.length===0");
            js("go(null);input.value='项目首页的内容';input.oninput()");
            ok("home draft isolated","JSON.parse(readState()).projects[0].homeDraft===input.value&&JSON.parse(readState()).projects[0].chats[0].draft.startsWith('草稿守护')");
            js("go(currentId);input.value='新版本';input.oninput();save()");
            edits.edit().putLong("generation",version).putString("edit",patch).commit();
            ok("stale edit cannot resurrect","JSON.parse(readState()).projects[0].chats[0].draft==='新版本'");
            edits.edit().putLong("generation",store.getLong("generation",-1)).putString("edit",new JSONObject(patch).put("cwd","/elsewhere").toString()).commit();
            ok("cross-project replay ignored","JSON.parse(readState()).projects[0].chats[0].draft==='新版本'");
            edits.edit().putString("edit","invalid").commit();
            ok("damaged edit falls back","JSON.parse(readState()).projects[0].chats[0].draft==='新版本'");
            js("input.value='';input.oninput()");
            ok("empty string replaces old draft","JSON.parse(readState()).projects[0].chats[0].draft===''&&pendingEdit");
            js("save()");
            if(edits.contains("edit"))throw new AssertionError("stale edit");
            t.log.append("\nPASS edit cleared after full save");
            long before=store.getLong("generation",0);
            String unchanged=store.getString("state",null);
            if(!host.workspace.write(unchanged)||store.getLong("generation",0)!=before)
                throw new AssertionError("redundant state write");
            if(!host.workspace.draft(patch)||!host.workspace.write(unchanged)||edits.contains("edit")||
                store.getLong("generation",0)==before||!host.workspace.read().equals(unchanged))
                throw new AssertionError("reverted text resurrected");
            t.log.append("\nPASS unchanged snapshot skipped, reverted draft still cleared");
        }finally{
            js("save=()=>true;reconnect=()=>{}");
            host.workspace.write(old);
        }
    }
    void compare()throws Exception{
        js("qa280.history();current().older=null;state.reduceMotion=true;theme();sc.scrollTop=1810;"+
           "window.keepExchange=exchangeTimeline; window.keepPersist=persistEdit;window.cases280={};"+
           "window.time280=(key,fn)=>{const before=performance.now();fn();void sc.scrollHeight;(cases280[key]??=[]).push(+(performance.now()-before).toFixed(1))}");
        for(int i=0;i<32;i++){
            int mode=i%4==0||i%4==3?1:0;
            js("forgetTimeline();exchangeTimeline="+(mode==1?"keepExchange":"()=>false")+";time280('switch"+mode+"',()=>{go(201);go(42)})");
            waitMs(1100);
            ok("roundtrip "+i,"input.value.includes('清单')&&Math.abs(sc.scrollTop-1810)<4&&document.querySelectorAll('.turn').length===365");
        }
        js("exchangeTimeline=keepExchange;forgetTimeline()");
        android.content.SharedPreferences store=host.getSharedPreferences("workspace",0);
        String old=store.getString("state",null);
        try{
            js("qa280.newState("+JSONObject.quote(t.cwd)+");proj().chats.push(...Array.from({length:350},(_,i)=>({id:i,draft:'',title:'备忘录'+i,messages:[]})));save()");
            for(int count:new int[]{100,3000}){
                js("proj().outputs=Array.from({length:"+count+"},(_,i)=>({path:'行程手记/旅行记录'+i+'.txt',remote:'QA',turn:'item'+i}));save()");
                for(int i=0;i<64;i++){
                    int mode=i%4==0||i%4==3?1:0;
                    js("persistEdit="+(mode==1?"keepPersist":"save")+";time280('draft"+count+"_"+mode+"',()=>{input.value+='输入';input.oninput()})");
                    waitMs(150);
                }
                ok("saved all "+count,"JSON.parse(readState()).projects[0].chats[0].draft===input.value&&JSON.parse(readState()).projects[0].outputs.length==="+count);
            }
            t.log.append("\nA/B "+js("JSON.stringify(cases280)"));
        }finally{
            js("save=()=>true;reconnect=()=>{};persistEdit=keepPersist");
            if(!host.workspace.write(old))throw new AssertionError("QA restore");
        }
    }
    void search()throws Exception{
        js("qa280.history(150);qa280.search();search();$('#needle').blur();$('#needle').value='树影';$('#searchScope').value=String(state.pid);fullSearch()");
        ok("60 of 120 matches","hits.length===120&&document.querySelectorAll('.hit').length===60&&!$('#showMoreResults').hidden&&$('#stopSearch').hidden");
        tap("#showMoreResults");
        ok("more matches","document.querySelectorAll('.hit').length===120&&$('#showMoreResults').hidden");
        tap("[data-a='hit:85']");
        ok("open exact turn","$('.located')?.dataset.turn==='r85'&&$('#context [data-a=returnSearch]')&&CSS.highlights.has('found-text')");
        screen(580);
        double position=Double.parseDouble(js("returnResults.top"));
        tap("#context [data-a=returnSearch]");
        ok("search restored with scroll and filter","$('#needle').value==='树影'&&$('#searchScope').value==='2'&&document.querySelectorAll('.hit').length===120&&Math.abs(sheet.scrollTop-"+position+")<5&&qa280.findCount===1");
        tap("[data-a='hit:19']");
        js("navigateBack()");
        ok("system back restores results","body.classList.contains('modal')&&$('#matches .hit')&&qa280.findCount===1");
        js("sheet.scrollTop=0;qa280.search('slow');fullSearch()");
        ok("partial hits","hits.length===3&&!$('#stopSearch').hidden");
        tap("#stopSearch");
        waitMs(1300);
        ok("cancellation rejects late result","hits.length===3&&$('#progress').textContent.includes('停止')&&$('#stopSearch').hidden");
        screen(581);
        js("qa280.search('lateError');fullSearch()");
        ok("first page before error","hits.length===3");
        js("$('#needle').value='不相关';$('#needle').dispatchEvent(new Event('input'))");
        waitMs(1250);
        ok("late failure never overwrites live query","hits.length===0&&!$('#matches .hit')&&$('#progress').textContent.includes('已读')");
        js("qa280.search();$('#needle').value='树影';fullSearch()");
        ok("retry after cancellation","hits.length===120");
        tap("[data-a='hit:8']");
        tap("#leaveSearch");
        ok("explicit exit removes search state","!returnResults&&!hits.length&&!$('#leaveSearch')&&input.value==='散步清单 · 不应被覆盖'");
    }

    void hubShortcuts()throws Exception{
        js("qa280.drafts();proj().outputs=[];window.hubFilter=txt=>{$('#query').value=txt;$('#query').dispatchEvent(new Event('input'))}");
        tap("nav [data-a=hub]");
        ok("hub cards and links","document.querySelectorAll('.tile').length===9&&document.querySelectorAll('.toolLink').length===12");
        screen(590);
        js("hubFilter('DRAFTS')");
        tap("[data-a='pinQuick:drafts']");
        ok("pin with no navigation","state.pinnedTool==='drafts'&&$('nav [data-a=\"quick:drafts\"]')&&!body.classList.contains('modal')");
        tap("nav [data-a='quick:drafts']");
        ok("quick access to five drafts","document.querySelectorAll('[data-draft]').length===5");
        js("navigateBack()");
        ok("search still applied","$('#query').value==='DRAFTS'&&document.querySelectorAll('.toolLink').length===1");
        tap("[data-a='pinQuick:drafts']");
        ok("unpin defaults to projects","!state.pinnedTool&&$('nav [data-a=projects]')");
        js("hubFilter('项目 文件')");
        ok("compound query","document.querySelectorAll('.toolLink').length===2");
        js("hubFilter('草稿');window.findTool=composing=>$('#query').dispatchEvent(new KeyboardEvent('keydown',{key:'Enter',isComposing:composing}));findTool(true)");
        ok("no search action during IME composition","!body.classList.contains('modal')");
        js("findTool(false)");
        ok("single result keyboard shortcut","body.classList.contains('modal')&&$('#draftList')");
        js("closePanel();hubFilter('');state.mode='light';theme();$('#tiles').scrollTop=$('#tiles').scrollHeight");
        waitMs(430);
        tap("[data-a='pinQuick:git']");
        ok("pin stays at row","$('#tiles').scrollTop>100&&state.pinnedTool==='git'");
        screen(591);
        js("window.saveOk=save;save=()=>false;pinTool('prefs');save=saveOk");
        ok("failed change rolled back","state.pinnedTool==='git'&&$('nav [data-a=\"quick:git\"]')");
        String[][] checks={
            {"outputs","#findOutput"},{"find","#needle"},{"files","#sheet [data-do=mkdir]"},{"create","#newProject"},
            {"schedule","#sheet [data-do=create]"},{"git","#sheet [data-do=branch]"},{"memory","#memorySearch"},
            {"updates","#releaseState"},{"connection","#sheet [data-a=refresh]"},{"account","#profileView"},{"prefs",".prefsView"}
        };
        for(String[] pair:checks){
            tap("#tiles [data-a='quick:"+pair[0]+"']");
            ok("open "+pair[0],"body.classList.contains('modal')&&$('"+pair[1]+"')");
            js("closePanel()");waitMs(360);
        }
        js("preferences()");
        tap("[data-a=unpin]");
        ok("restore from preferences","!state.pinnedTool&&$('nav [data-a=projects]')&&!$('#sheet [data-a=unpin]')");
        js("closePanel();hubFilter('通透')");
        tap("[data-index='6']");
        ok("appearance alias","body.classList.contains('modal')&&$('.skins')");
        js("closePanel();hubFilter('');state.mode='dark';theme()");
        resize(320,460,145);
        ok("small hub cards fit","$('#tiles').clientWidth+1>=$('#tiles').scrollWidth&&document.documentElement.scrollWidth<=innerWidth+1");
        js("hubFilter('任务')");
        screen(592);
        ok("task aliases","$('.tile')&&$('.toolLink')&&$('#tiles').clientWidth+1>=$('#tiles').scrollWidth");
        js("hubFilter('🔍 无匹配 🪴')");
        ok("no stale rows","$('.noTools')&&!$('.tile')&&!$('.toolLink')");
        js("navigateBack()");
        ok("hub preserves original chat","current()===qa280.c&&input.value.includes('咖啡店')&&!current().pending");
    }

    // This optional release check is deliberately separate from routine UI
    // tests. The argument must authenticate the exact local, self-contained file.
    void acceptance()throws Exception{
        if(t.reviewSha==null||!t.reviewSha.matches("[a-f0-9]{64}"))throw new AssertionError("supply reviewSha");
        js("proj().cwd="+JSONObject.quote(t.cwd)+";rpc=real280;current().messages[0].a='已生成 /sdcard/Download/Pixel-Codex-3.0.0.html';paint(current())");
        tap(".chatFile");
        t.check("local review loaded","$('.fileBody [data-web=run]')&&$('.fileBody pre').textContent.includes('离线验收')&&!livePreview",26000);
        String raw=(String)new org.json.JSONTokener(js("$('.fileBody pre').textContent")).nextValue();
        StringBuilder hash=new StringBuilder();
        for(byte b:java.security.MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)))hash.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
        if(!t.reviewSha.equals(hash.toString()))throw new AssertionError("unexpected review document");
        t.log.append("\nPASS exact review contents");
        tap(".fileBody [data-web=run]");
        t.check("review ready","livePreview?.state==='ready'",12000);
        String pkg=host.getPackageName();
        waitMs(650);
        t.click272("查看旧版",pkg);
        t.find272("返回新版",pkg,3800);
        t.click272("返回新版",pkg);
        t.find272("查看旧版",pkg,3800);
        t.log.append("\nPASS compare old and new");
        js("stopWeb()");
        ok("dismiss preview","!livePreview");
    }
    void resumeWorkspace()throws Exception{
        js("qa280.history();state.skin='glass';theme();go(201);input.value='切后台前的草稿';input.oninput();draftEditor();qa280.edit('切后台前的草稿 🍁');$('#largeDraft').blur()");
        waitMs(600);
        ok("long page cached before background","!!recentTimeline&&input.value==='切后台前的草稿 🍁'");
        try{
            t.runOnMainSync(()->host.startActivity(new android.content.Intent(host,SplitPeer.class)
              .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK|android.content.Intent.FLAG_ACTIVITY_MULTIPLE_TASK)));
            for(int n=0;n<45&&!SplitPeer.visible;n++)waitMs(120);
            if(!SplitPeer.visible||t.w.hasWindowFocus())throw new AssertionError("peer foreground");
            waitMs(1200);
        }finally{t.runOnMainSync(SplitPeer::leave);}
        for(int n=0;n<60&&!t.w.hasWindowFocus();n++)waitMs(100);
        if(!t.w.hasWindowFocus())throw new AssertionError("host did not resume");
        ok("cache released and draft preserved","!document.hidden&&!recentTimeline&&body.classList.contains('modal')&&$('#largeDraft').value===input.value&&input.value==='切后台前的草稿 🍁'&&current().id===201&&!current().pending");
        tap("#finishDraft");
        js("go(42)");
        ok("rebuild on return","document.querySelectorAll('.turn').length===365&&input.value==='散步清单 · 不应被覆盖'");
        js("go(201)");
        ok("resumed draft still separate","input.value==='切后台前的草稿 🍁'&&!current().pending");
    }


    void liquid()throws Exception{
        js("qa280.drafts();state.skin='glass';theme();go(null);proj().outputs=[];input.value='';sizeInput()");
        waitMs(650);screen(600);
        js("state.mode='light';theme()");waitMs(350);screen(614);
        js("state.mode='dark';theme()");waitMs(250);
        tap("header [data-a=menu]");
        ok("glass drawer","parseFloat(getComputedStyle(aside).opacity)>.99&&(nativePanel?.active||getComputedStyle(aside).backdropFilter.includes('blur'))");
        screen(601);
        js("preferences()");screen(602);
        tap("[data-a=settings]");screen(603);
        tap("#reduceGlass");
        ok("reduce transparency","state.reduceGlass&&getComputedStyle(sheet).backdropFilter==='none'");
        tap("#reduceGlass");
        js("go(42)");waitMs(480);screen(604);
        ok("refraction loaded","document.querySelectorAll('#liquid-lens feDisplacementMap').length===1&&lens321($('nav')).includes('liquid-lens')");
        tap("nav [data-a=hub]");waitMs(430);screen(605);
        js("$('#tiles').scrollTop=90");waitMs(360);screen(606);
        js("window.band=document.createElement('div');band.style.cssText='position:absolute;inset:0;pointer-events:none;z-index:1;background:repeating-linear-gradient(65deg,#f8a63d 0 23px,#3157da 23px 46px,#39ba9b 46px 69px)';$('#app').append(band)");
        waitMs(210);screen(612);
        js("body.style.setProperty('--warp','none')");
        waitMs(210);screen(613);
        js("band.remove();body.style.removeProperty('--warp')");
        tap("nav [data-a=projects]");waitMs(420);screen(607);
        js("qa280.history();sc.scrollTop=1800");waitMs(440);screen(608);
        tap("header [data-a=menu]");screen(609);
        js("closePanel();go(42);state.mode='light';theme();sc.scrollTop=2100");waitMs(480);screen(610);
        js("drawer()");waitMs(400);screen(611);
        js("closePanel();state.mode='dark';theme();go(42);toEnd()");waitMs(440);
        ok("bottom clear of tray","flow.lastElementChild.getBoundingClientRect().bottom<=$('footer').getBoundingClientRect().top+1");
        t.runOnMainSync(()->{
            AppSheet d=new AppSheet(host,"界面测试",null,0);
            d.setMessage("预览页面 · 只使用测试内容");d.action("完成",true,d::dismiss);d.show();
        });
        waitMs(750);
        android.graphics.RenderEffect[] sample=new android.graphics.RenderEffect[3];
        t.runOnMainSync(()->{
            sample[0]=host.sheetLens.activeEffect();
            host.sheet.refresh();
            sample[1]=host.sheetLens.activeEffect();
            host.sheet.setMessage("增加一行\n改变面板高度\n检查原生折射范围");
        });
        waitMs(340);
        t.runOnMainSync(()->{
            sample[2]=host.sheetLens.activeEffect();
            host.sheet.dismiss();
        });
        if(sample[0]==null||sample[0]!=sample[1]||sample[2]==null||sample[1]==sample[2])
            throw new AssertionError("native lens refresh / resize");
        waitMs(520);
        if(host.sheetLens.activeEffect()!=null)throw new AssertionError("native lens survived dismiss");
        t.log.append("\nPASS Android native refraction reuse, resize and release");
        ok("native closed","!body.classList.contains('modal')");
    }


    void gradients()throws Exception{
        js("qa280.drafts();state.mode='dark';theme();go(null);input.value='';sizeInput();if(!deckOpen)toggleDeck();window.fx302=$('#liquid-lens')");
        ok("packaged filter sRGB","getComputedStyle(fx302).colorInterpolationFilters.toLowerCase()==='srgb'");
        js("fx302.removeAttribute('color-interpolation-filters')");
        waitMs(520);
        t.log.append("\nreference filter "+js("getComputedStyle(fx302).colorInterpolationFilters"));
        screen(620);
        js("fx302.setAttribute('color-interpolation-filters','sRGB')");
        ok("sRGB actually in effect","getComputedStyle(fx302).colorInterpolationFilters.toLowerCase()==='srgb'");
        screen(621);
        js("state.mode='light';theme()");
        screen(622);
        js("state.mode='dark';theme();qa280.history(65);sc.scrollTop=1800");
        screen(623);
        js("drawer()");waitMs(350);screen(624);
        js("closePanel();settings()");waitMs(320);screen(625);
    }

    void terminalIcons()throws Exception{
        js("service.termux=true;state.skin='glass';state.mode='dark';theme();go(42);"+
           "window.icons321=()=>['#threadCLI','#threadDirectory','#threadMore'].map(k=>{const r=$(k+' svg').getBoundingClientRect();return [r.x+r.width/2,r.y+r.height/2,r.width,r.height].map(v=>Math.round(v*devicePixelRatio))})");
        for(int k=0;k<2;k++){
            if(k==1){resize(320,540,115);js("state.mode='light';theme()");}
            waitMs(400);
            t.log.append("\nicons "+k+" "+js("icons321()"));
            ok("icon glyphs "+k,"!$('#threadCLI').textContent&&$('#threadCLI').ariaLabel.includes('Termux')&&!$('#threadCLI').hidden&&icons321().length===3");
            ok("aligned tools "+k,"(()=>{const [a,b,c]=icons321();return [b,c].every(q=>q.slice(1).every((v,j)=>Math.abs(a[j+1]-v)<=1))&&Math.abs(b[0]*2-a[0]-c[0])<=1&&$('#threadTools').getBoundingClientRect().right<=innerWidth})()");
            screen(770+k,true);
        }
        js("window.calls321=0;window.fail321=rpc;rpc=(op,d)=>{if(op!=='termuxOpen'||d.remote!==current().remote||'text' in d)throw Error('request');calls321++;return new Promise(resolve=>setTimeout(()=>resolve({thread:'wrong'}),100))};input.value='保留草稿';input.oninput();openTerminal();openTerminal()");
        waitMs(260);
        ok("wrong thread blocked and repeated press ignored","calls321===1&&!openingTerminal&&input.value==='保留草稿'&&$('#toast').textContent==='会话核对失败'");
        js("rpc=fail321;go(null)");
        ok("hidden on home","$('#threadCLI').hidden");
    }
    void terminal()throws Exception{
        // Select an existing QA conversation. Do not inject any terminal input.
        js("rpc=window.real280;state.skin='glass';state.mode='dark';theme();"+
           "window.testCLI=(async()=>{const cwd="+JSONObject.quote(t.cwd)+";const {chats}=await rpc('list',{cwd});"+
           "for(const {remote} of chats){const read=await rpc('read',{cwd,remote});if(!read.messages.length||read.active)continue;"+
           "proj().cwd=cwd;proj().readonly=true;Object.assign(current(),{remote,messages:read.messages,draft:'独立草稿🔍',loaded:true});"+
           "window.original32=current().messages.map(m=>m.id);window.tid32=remote;render(false);return}})();"+
           "window.reconnect=()=>loadCurrent(true);window.call32=rpc;rpc=async(op,d)=>{const v=await call32(op,d);if(op==='termuxOpen')window.hand32=v;return v}");
        t.check("QA thread loaded","!!window.tid32&&service.termux&&!$('#threadCLI').hidden",8000);
        for(int attempt=0;attempt<2;attempt++){
            tap("#threadCLI");
            android.app.UiAutomation ui=t.getUiAutomation();
            long end=SystemClock.elapsedRealtime()+8500;
            boolean reached=false;
            do{
                waitMs(250);
                android.view.accessibility.AccessibilityNodeInfo root=ui.getRootInActiveWindow();
                reached=root!=null&&"com.termux".contentEquals(String.valueOf(root.getPackageName()));
            }while(!reached&&SystemClock.elapsedRealtime()<end);
            if(!reached)throw new AssertionError("Termux not in foreground "+js("[$('#toast').textContent,!!window.hand32]"));
            waitMs(2100);
            t.log.append("\nPASS real Termux foreground "+attempt);
            // With a visible IME Android consumes the first Back to dismiss it.
            for(int back=0;back<2&&!t.w.hasWindowFocus();back++){
                android.view.accessibility.AccessibilityNodeInfo active=ui.getRootInActiveWindow();
                if(active==null||!"com.termux".contentEquals(String.valueOf(active.getPackageName())))
                    throw new AssertionError("foreground changed");
                if(!ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK))
                    throw new AssertionError("Back rejected");
                end=SystemClock.elapsedRealtime()+(back==0?1600:5000);
                while(!t.w.hasWindowFocus()&&SystemClock.elapsedRealtime()<end)waitMs(150);
                t.log.append("\nBack ").append(back+1).append(", chat focused ").append(t.w.hasWindowFocus());
            }
            if(!t.w.hasWindowFocus())throw new AssertionError("waiting for return");
            t.check("same thread, no duplicates","window.hand32?.thread===tid32&&!current().loading&&current().loaded&&JSON.stringify(current().messages.map(m=>m.id))===JSON.stringify(original32)",6500);
            ok("chat and its draft preserved","current().remote===tid32&&input.value==='独立草稿🔍'&&!$('#app').inert");
            if(attempt>0)ok("same session after return","hand32.reused");
        }
    }
    void navGeometry()throws Exception{
        js("state.skin='glass';state.mode='dark';delete state.pinTool;theme();go(null);"+
           "window.geometry=()=>['nav','nav button[aria-current=page]','nav .navIndicator','nav button[aria-current=page] svg','nav button[aria-current=page] .navTitle'].map(sel=>{const r=$(sel).getBoundingClientRect();return [r.width,r.height,innerHeight-r.bottom].map(x=>Math.round(x*devicePixelRatio))})");
        t.log.append("\nborder area "+js("CSS.supports('background-clip','border-area')"));
        for(int k=0;k<3;k++){
            if(k==1){resize(320,540,110);js("state.mode='light';theme()");}
            if(k==2)resize(388,318,100);
            waitMs(450);
            js("window.baseNav=geometry();window.jumps=[];window.checkNav=true;requestAnimationFrame(function observe(){if(!checkNav)return;const r=geometry()[0];if(r.some((v,i)=>v!==baseNav[0][i]))jumps.push(r);requestAnimationFrame(observe)})");
            int i=0;
            for(String which:new String[]{"home","projects","hub","home"}){
                tap("nav [data-a="+which+"]");waitMs(540);
                t.log.append("\n"+k+" "+which+" "+js("geometry()"));
                ok("aligned "+k+" "+which,"$('nav [aria-current=page]').dataset.a==='"+which+"'&&geometry().every((a,j)=>a.every((n,i)=>Math.abs(n-baseNav[j][i])<=1))");
                if(k==0&&i<3)screen(730+i,true);
                i++;
            }
            js("checkNav=false");
            ok("no vertical jump "+k,"jumps.length===0");
        }
    }
    void editor()throws Exception{
        js("state.skin='glass';state.mode='dark';theme();go(42);input.value='';input.oninput()");
        ok("short composer","$('#expandDraft').hidden&&input.clientHeight<=26");
        js("input.value='一行很长的中文'.repeat(35);input.oninput();input.setSelectionRange(7,11,'backward')");
        ok("long composer","input.scrollHeight>input.clientHeight&&!$('#expandDraft').hidden");
        tap("#expandDraft");
        ok("full window draft","sheet.getBoundingClientRect().top<1&&Math.abs(sheet.clientWidth-innerWidth)<2&&$('#largeDraft').value===input.value");
        ok("draft above keyboard","$('#largeDraft').getBoundingClientRect().bottom<=$('#finishDraft').getBoundingClientRect().top&&sheet.scrollWidth<=sheet.clientWidth+1");
        ok("selection to editor","$('#largeDraft').selectionStart===7&&$('#largeDraft').selectionEnd===11");
        tap(".showKeys");
        js("window.test31=$('#largeDraft');test31.setSelectionRange(6,6)");
        tap("[data-key=left]");
        ok("native left","test31.selectionStart===5&&test31.selectionEnd===5");
        tap("[data-key=shift]");tap("[data-key=right]");
        ok("native shift right","test31.selectionStart===5&&test31.selectionEnd===6");
        tap("[data-key=shift]");tap("[data-key=home]");
        ok("native line start","test31.selectionStart===0");
        tap("[data-key=down]");
        ok("native line down","test31.selectionStart>0");
        tap("[data-key=up]");
        ok("native line up","test31.selectionStart===0");
        tap("[data-key=end]");
        ok("native line end","test31.selectionStart>0");
        js("test31.setSelectionRange(5,6)");
        tap("[data-key=tab]");
        ok("literal tab edits draft","test31.value[5]==='\\t'&&test31.value===input.value");
        screen(720);
        js("test31.setSelectionRange(3,6,'forward')");
        tap("#finishDraft");
        ok("selection and text returned","input.selectionStart===3&&input.selectionEnd===6&&input.value[5]==='\\t'&&!body.classList.contains('modal')");
        js("state.mode='light';theme();editMemory()");
        tap(".fieldLaunch");
        ok("form expands in place","sheet.classList.contains('fieldFull')&&$('.fieldText').maxLength===240&&$('.fieldText').form&&$('.fieldText').clientHeight>100");
        js("window.origField=$('.fieldText');origField.value='测试偏好🍁';origField.dispatchEvent(new Event('input'));origField.setSelectionRange(1,3)");
        screen(721);
        tap(".fieldDone");
        ok("finish keeps form unsubmitted","!editingField&&body.classList.contains('modal')&&origField===$('#sheet textarea')&&origField.value==='测试偏好🍁'&&origField.selectionStart===1&&origField.selectionEnd===3&&proj().memory!==origField.value");
        js("closePanel();editDocument(proj(),'demo.txt',{text:'abc\\r\\ndef',stamp:1})");
        tap(".fieldLaunch");
        js("$('.fieldText').value+='\\n文件尚未保存';$('.fieldText').dispatchEvent(new Event('input'));navigateBack()");
        ok("back only collapses file","!editingField&&$('#sheet .sourceEditor').value.endsWith('尚未保存')&&$('#sheetTitle').textContent==='demo.txt'");
        js("navigateBack()");
        ok("existing unsaved guard","!!$('[data-do=stay]')");
        js("for(const [id,n] of [['correction',8000],['jobText',6000],['commitMessage',500]]){desk('编辑','<textarea id='+id+' maxlength='+n+'></textarea>');$('.fieldLaunch').click();if($('.fieldText').maxLength!==n)throw Error('limit');navigateBack();closePanel()}");
        ok("secondary fields release","!editingField&&!body.classList.contains('open')");
        resize(320,310,100);
        js("go(42);input.value='测'.repeat(60);input.oninput()");
        ok("actual overflow under 65 characters","input.scrollHeight>input.clientHeight&&!$('#expandDraft').hidden");
        js("draftEditor();$('#largeDraft').blur()");
        waitMs(450);
        ok("compact draft controls","sheet.scrollWidth<=sheet.clientWidth+1&&$('#finishDraft').getBoundingClientRect().right<=innerWidth");
    }
    void awaitSession(boolean expected)throws Exception{
        for(int i=0;i<60&&WorkspaceSession.active()!=expected;i++)waitMs(50);
        if(WorkspaceSession.active()!=expected||WorkspaceSession.enabled(host)!=expected)
            throw new AssertionError("workspace session did not change");
        t.log.append("\nPASS session active = "+expected);
    }
    // Runs outside the page-based suite as the test removes the entire QA task.
    void residentExit()throws Exception{
        try{
            t.runOnMainSync(()->WorkspaceSession.set(host,true));
            awaitSession(true);
            t.runOnMainSync(()->host.moveTaskToBack(true));
            waitMs(1300);
            awaitSession(true);
            t.runOnMainSync(host::finishAndRemoveTask);

            waitMs(1200);
            if(!WorkspaceSession.active()||!host.isDestroyed()||!WorkspaceSession.enabled(host))
                throw new AssertionError("task removal must retain the session");
            t.log.append("\nPASS removing QA task preserves session");
            MainActivity reopened=(MainActivity)t.startActivitySync(new android.content.Intent(
                t.getTargetContext(),MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            if(reopened==host)throw new AssertionError("task was not removed");
            awaitSession(true);
            t.log.append("\nPASS explicit launch restores session");
        }finally{t.runOnMainSync(()->WorkspaceSession.set(host,false));}
    }
    void resident()throws Exception{
        try{
            t.runOnMainSync(()->WorkspaceSession.set(host,false));
            awaitSession(false);
            js("preferences()");
            ok("resident off in settings","$('[data-a=resident] small').textContent==='已关闭'");
            tap("[data-a=resident]");
            ok("explain quick return","$('#residentPanel')&&$('[data-a=residentOn]')");
            tap("[data-a=residentOn]");
            awaitSession(true);
            ok("session started","PixelDevice.resident()&&$('[data-a=residentOff]')");
            tap("[data-a=preferences]");
            ok("resident on in settings","$('[data-a=resident] small').textContent==='已开启'");
            tap("[data-a=resident]");
            tap("[data-a=residentOff]");
            awaitSession(false);
            ok("session disabled","!PixelDevice.resident()&&$('[data-a=residentOn]')");
            tap("[data-a=residentOn]");
            awaitSession(true);
            android.app.NotificationManager nm=host.getSystemService(android.app.NotificationManager.class);
            if(nm.areNotificationsEnabled()){
                android.app.Notification note=null;
                for(android.service.notification.StatusBarNotification item:nm.getActiveNotifications())
                    if(item.getId()==172)note=item.getNotification();
                if(note==null||note.contentIntent==null||(note.actions!=null&&note.actions.length!=0))
                    throw new AssertionError("session notification");
                awaitSession(true);
                t.log.append("\nPASS notification returns to app without an accidental exit action");
            }
        }finally{
            t.runOnMainSync(()->WorkspaceSession.set(host,false));
        }
    }
    void idle()throws Exception{
        js("state.skin='glass';theme();qa280.history();go(42);input.blur();sc.scrollTop=1500");
        waitMs(1500);
        if(android.os.Build.VERSION.SDK_INT>=36){
            float[] rates=new float[3];
            t.runOnMainSync(()->rates[0]=t.w.getRequestedFrameRate());
            long start=SystemClock.uptimeMillis();
            t.touch(start,0,270,480);
            t.runOnMainSync(()->rates[1]=t.w.getRequestedFrameRate());
            t.touch(start,3,270,480);
            waitMs(1100);
            t.runOnMainSync(()->rates[2]=t.w.getRequestedFrameRate());
            t.log.append("\nrequested Hz "+java.util.Arrays.toString(rates));
            if(Float.compare(rates[0],rates[2])!=0)throw new AssertionError("refresh rate not released");
            t.log.append("\nPASS restore refresh policy");
        }
        java.util.concurrent.atomic.AtomicInteger frames=new java.util.concurrent.atomic.AtomicInteger();
        android.view.Window.OnFrameMetricsAvailableListener idle=(w,m,d)->frames.addAndGet(1+d);
        t.runOnMainSync(()->host.getWindow().addOnFrameMetricsAvailableListener(idle,new Handler(Looper.getMainLooper())));
        try{
            for(String name:new String[]{"chat","more","home","settings"}){
                if(name.equals("more"))t.tapControl("#threadMore");
                if(name.equals("home"))js("go(null);input.blur()");
                if(name.equals("settings"))js("settings()");
                waitMs(1500);
                frames.set(0);
                long cpu=android.os.Process.getElapsedCpuTime();
                waitMs(4500);
                long used=android.os.Process.getElapsedCpuTime()-cpu;
                int n=frames.get();
                t.log.append("\nidle "+name+" frames="+n+" hostCPUms="+used+" duration=4500");
                if(n>15)throw new AssertionError("continuous idle redraw "+name);
                t.log.append("\nPASS settled "+name);
            }
        }finally{t.runOnMainSync(()->host.getWindow().removeOnFrameMetricsAvailableListener(idle));}
    }
    // PixelCopy precedes the hardware mask. Follow the measured komodo
    // contour independently of CSS and sample only on its visible side.
    void rim(int id,String corners)throws Exception{
        int threshold=host.darkMode?20:5;
        screen(id,true,host.sheet==null?host.getWindow():host.sheet.getWindow());
        Bitmap image=android.graphics.BitmapFactory.decodeFile(new File(host.getCacheDir(),"panel"+id+".png").getPath());
        try{
            int w=image.getWidth(),h=image.getHeight();
            float scale=Math.round(w*230f/1344f)/34.3f;
            android.graphics.Path path=new android.graphics.Path();
            path.moveTo(0,34.3f);
            path.cubicTo(.1f,29,-.2f,24.6f,.8f,20.1f);
            path.cubicTo(1.8f,15.6f,4,11,7.5f,7.5f);
            path.cubicTo(10.9f,4.1f,15.6f,1.8f,20.1f,.8f);
            path.cubicTo(24.6f,-.2f,29,0,34.3f,0);
            android.graphics.Matrix matrix=new android.graphics.Matrix();
            matrix.setScale(scale,scale);path.transform(matrix);
            android.graphics.PathMeasure curve=new android.graphics.PathMeasure(path,false);
            float[] pos=new float[2],tan=new float[2],depth={7,.85f,1.15f,1.5f,1.85f,2.15f};
            for(String name:corners.split(" ")){
                int min=255,missed=0;
                for(int i=0;i<404;i++){
                    curve.getPosTan(curve.getLength()*i/403,pos,tan);
                    int bg=0,peak=0;
                    for(float d:depth){
                        int x=Math.max(0,(int)(pos[0]-d*tan[1])),y=Math.max(0,(int)(pos[1]+d*tan[0]));
                        int color=image.getPixel(name.endsWith("R")?w-1-x:x,name.startsWith("B")?h-1-y:y);
                        if(d==7){bg=color;continue;}
                        for(int shift=0;shift<=16;shift+=8){
                            int delta=(color>>shift&255)-(bg>>shift&255);
                            peak=Math.max(peak,host.darkMode?delta:Math.abs(delta));
                        }
                    }
                    min=Math.min(min,peak);
                    if(peak<threshold)missed++;
                }
                t.log.append("\narc322 "+id+" "+name+" min="+min+" missed="+missed+"/404");
                if(missed!=0)throw new AssertionError("missing rim "+id+" "+name);
            }
        }finally{image.recycle();}
        t.log.append("\nPASS continuous rim "+id);
    }
    void drawerCorners()throws Exception{
        js("state.skin='glass';state.mode='dark';state.reduceMotion=state.reduceGlass=false;theme();go(null);"+
           "window.geometry322=e=>{const s=getComputedStyle(e);return [s.borderRadius,s.cornerShape,e.getBoundingClientRect().toJSON()]};"+
           "window.edge322=(e,c)=>parseFloat(getComputedStyle(e)['border'+c+'Radius'])*devicePixelRatio");
        waitMs(560);
        js("drawer()");
        rim(810,"TL BL");
        t.log.append("\ngeometry "+js("[innerWidth,innerHeight,devicePixelRatio,geometry322(aside),getComputedStyle(aside,'::before').cornerShape]"));
        ok("left rim follows both rounded corners","smoothScreen===15&&['TopLeft','BottomLeft'].every(c=>Math.abs(edge322(aside,c)-Math.round(screen.width*devicePixelRatio*230/1344)*146/173)<.15)");
        ok("free edge and rim inherit shape","getComputedStyle(aside,'::before').cornerShape===getComputedStyle(aside).cornerShape&&getComputedStyle(aside).borderTopRightRadius==='36px'");
        ok("drawer content clear of rim","$('#list .row').getBoundingClientRect().top>=parseFloat(getComputedStyle(body).getPropertyValue('--top'))&&$('.identity').getBoundingClientRect().bottom<=innerHeight-parseFloat(getComputedStyle(body).getPropertyValue('--bot'))");
        js("state.mode='light';theme()");
        rim(811,"TL BL");
        js("closePanel();state.mode='dark';theme()");
        waitMs(460);
        tap("header [data-a=menu]");
        ok("native drawer","nativePanel?.active&&nativePanel.side");
        rim(812,"TL BL");
        drag("aside",-100,1,true);
        ok("cancel restores native drawer","nativePanel?.active&&body.classList.contains('drawer')&&!slide");
        rim(813,"TL BL");
        js("invalidatePanel()");
        rim(814,"TL BL");
        js("closePanel();go(42)");
        waitMs(500);
        drag("#stage",250,1,false);
        ok("swipe opens drawer","body.classList.contains('drawer')&&!slide");
        rim(820,"TL BL");
        js("closePanel()");
        waitMs(450);
        tap("#threadMore");
        ok("native sheet","nativePanel?.active&&!nativePanel.side");
        rim(815,"BL BR");
        t.log.append("\ngeometry "+js("[geometry322(sheet),geometry322($('#sheetLens'))]"));
        ok("sheet matches bottom corners","edge322(sheet,'BottomLeft')>0&&edge322(sheet,'BottomRight')===edge322(aside,'BottomLeft')&&getComputedStyle(sheet).borderRadius===getComputedStyle($('#sheetLens')).borderRadius");
        js("invalidatePanel()");
        rim(816,"BL BR");
        js("closePanel();draftEditor();$('#largeDraft').blur()");
        waitMs(500);
        rim(817,"TL TR BL BR");
        ok("editor matches all four corners","['TopLeft','TopRight','BottomLeft','BottomRight'].every(c=>edge322(sheet,c)===edge322(aside,'TopLeft'))");
        t.tapControl("#largeDraft");
        ok("keyboard leaves square lower seam","body.classList.contains('ime')&&edge322(sheet,'BottomLeft')===0&&edge322(sheet,'BottomRight')===0&&edge322(sheet,'TopLeft')>0");
        js("$('#largeDraft').blur()");
        ok("bottom corners return with keyboard hidden","!body.classList.contains('ime')&&edge322(sheet,'BottomLeft')>0");
        js("closePanel()");
        waitMs(500);
        t.runOnMainSync(()->{
            AppSheet d=new AppSheet(host,"界面测试",null,0);
            d.setMessage("贴底面板");d.action("完成",true,d::dismiss);d.show();
        });
        waitMs(450);
        rim(818,"BL BR");
        t.runOnMainSync(()->host.sheet.dismiss());
        waitMs(400);
        js("state.reduceGlass=true;theme();drawer()");
        rim(819,"TL BL");
        ok("reduced transparency retains outline","edge322(aside,'TopLeft')>0&&getComputedStyle(aside).backdropFilter==='none'");
        js("closePanel()");
    }
    void drawerGlass()throws Exception{
        js("state.skin='glass';state.mode='dark';theme();go(42);drawer();body.classList.add('sliding');"+
           "window.old31=document.createElement('style');old31.textContent='body[data-skin=glass] #shade~aside{box-shadow:inset 0 1px var(--spec),inset 1px 0 var(--shine),inset -1px 0 var(--shine),inset 0 -1px var(--refract),inset 0 0 11px var(--finish),0 12px 38px var(--fall)} body[data-skin=glass] aside::before{background-clip:border-box;background-origin:padding-box;background-repeat:repeat;padding:1px;border:none;mask:linear-gradient(#000 0 0) content-box,linear-gradient(#000 0 0);mask-composite:exclude}'");
        int id=700;
        for(String mode:new String[]{"dark","light"}){
            js("state.mode='"+mode+"';theme()");
            for(String p:new String[]{".5",".96","1"}){
                js("aside.style.setProperty('--drawer-progress','"+p+"');shade.style.setProperty('--drawer-progress','"+p+"');document.head.append(old31)");
                screen(id++,true);
                js("old31.remove()");
                screen(id++,true);
                ok(mode+" rim layer "+p,"getComputedStyle(aside,'::before').transform!=='none'&&getComputedStyle(aside).maskImage.includes('gradient')");
            }
        }
        js("body.classList.remove('sliding');aside.style.removeProperty('--drawer-progress');shade.style.removeProperty('--drawer-progress');closePanel()");
    }
    void replies()throws Exception{
        if(!host.repliesReady())throw new AssertionError("no native port");
        String key=new org.json.JSONArray(js("[pageId]")).getString(0);
        String payload="测试\\\n🌳'\u2028".repeat(32000);
        String line=new JSONObject().put("ok",true).put("data",payload).toString();
        for(boolean nativePort:new boolean[]{false,true}){
            String prefix=(nativePort?key:"compat")+"-";
            js("window.results31=[];for(let i=0;i<6;i++)calls.set('"+prefix+"'+i,{resolve:v=>results31.push([i,v.length,v.slice(-2)]),reject:()=>results31.push('error')})");
            long start=SystemClock.elapsedRealtime();
            for(int i=5;i>=0;i--)host.reply(prefix+i,line);
            long posted=SystemClock.elapsedRealtime();
            String result="false";
            while(SystemClock.elapsedRealtime()-start<5000){
                result=js("results31.length===6&&results31.every(([n,len,end],i)=>n===5-i&&len==="+payload.length()+"&&end.charCodeAt(1)===8232)");
                if("true".equals(result))break;
                waitMs(4);
            }
            if(!"true".equals(result))throw new AssertionError("damaged response");
            t.log.append("\nPASS "+(nativePort?"channel":"compat")+" encode "+(posted-start)+" ms, decoded "+(SystemClock.elapsedRealtime()-start)+" ms");
        }
        js("calls.set(pageId+'-wrong',{resolve:()=>results31.push('unexpected'),reject:()=>results31.push('malformed')})");
        host.reply(key+"-wrong","{");
        ok("malformed data rejected","results31.at(-1)==='malformed'");
        host.reply(key+"-wrong",line);
        waitMs(150);
        ok("duplicate ignored","results31.length===7");
    }
    void frames(boolean menus)throws Exception{
        js("qa280.history();current().older=null;state.mode='dark';state.skin='glass';state.reduceMotion=false;theme();go(42);sc.scrollTop=2400");
        if(menus)js("service.termux=true;render(false);sc.scrollTop=2400;window.follow321=[];document.addEventListener('pointermove',e=>{if(grip)follow321.push([e.timeStamp,performance.now(),e.clientY,grip.y])})");
        waitMs(650);
        android.os.HandlerThread worker=new android.os.HandlerThread("UI measurements");
        worker.start();
        java.util.List<long[]> frames=new java.util.ArrayList<>();
        android.view.Window.OnFrameMetricsAvailableListener observer=(w,m,dropped)->{
            synchronized(frames){
                frames.add(new long[]{
                    m.getMetric(android.view.FrameMetrics.TOTAL_DURATION),
                    m.getMetric(android.view.FrameMetrics.GPU_DURATION),
                    m.getMetric(android.view.FrameMetrics.DEADLINE),
                    m.getMetric(android.view.FrameMetrics.INPUT_HANDLING_DURATION),
                    m.getMetric(android.view.FrameMetrics.ANIMATION_DURATION),
                    m.getMetric(android.view.FrameMetrics.LAYOUT_MEASURE_DURATION),
                    m.getMetric(android.view.FrameMetrics.DRAW_DURATION),
                    m.getMetric(android.view.FrameMetrics.SYNC_DURATION),
                    m.getMetric(android.view.FrameMetrics.COMMAND_ISSUE_DURATION),
                    m.getMetric(android.view.FrameMetrics.SWAP_BUFFERS_DURATION),
                    m.getMetric(android.view.FrameMetrics.UNKNOWN_DELAY_DURATION),
                    m.getMetric(android.view.FrameMetrics.INTENDED_VSYNC_TIMESTAMP),
                    m.getMetric(android.view.FrameMetrics.VSYNC_TIMESTAMP),dropped});
            }
        };
        t.runOnMainSync(()->host.getWindow().addOnFrameMetricsAvailableListener(observer,new Handler(worker.getLooper())));
        try{
            for(String name:menus?new String[]{"down","again","last"}:new String[]{"scroll","drawer","tabs"}){
                if(menus){
                    if(name.equals("down")){
                        synchronized(frames){frames.clear();}
                        t.tapControl("#threadMore");
                    }
                    waitMs(650);
                    ok("opened More","body.classList.contains('modal')&&$('#sheetTitle').textContent==='更多'");
                    if(name.equals("down")){
                        synchronized(frames){t.log.append("\nwindow enter "+new org.json.JSONArray(frames));}
                        screen(761,true);
                    }
                    ok("native compositor "+name,"nativePanel?.active&&document.documentElement.classList.contains('nativePanel')");
                    t.log.append("\nrenderer "+js("[!!nativePanel,nativePanel?.ready,nativePanel?.active]"));
                    js("follow321.length=0");
                }
                synchronized(frames){frames.clear();}
                js("window.active302=true;window.stamps302=[];requestAnimationFrame(function tick(t){stamps302.push(t);if(active302)requestAnimationFrame(tick)})");
                if(menus){
                    org.json.JSONArray rect=new org.json.JSONArray(js("(()=>{let r=sheet.getBoundingClientRect();return [r.x+r.width/2,r.y+19,r.height]})()"));
                    int x=Math.round((float)rect.getDouble(0)*density),y=Math.round((float)rect.getDouble(1)*density);
                    int distance=Math.round((float)rect.getDouble(2)*density*.58f);
                    long down=SystemClock.uptimeMillis();
                    t.touch(down,0,x,y);
                    for(int i=1;i<=225;i++){
                        long target=down+Math.round(i*(1000./120));
                        long now=SystemClock.uptimeMillis();
                        if(now>target+7&&i<225)continue;
                        if(target>now)waitMs(target-now);
                        t.touch(down,2,x,y+Math.round(distance*i/225f));
                    }
                    waitMs(170);
                    ok("finger position "+name,"grip&&Math.abs(grip.y/grip.height-.58)<.01");
                    if(!host.panelMotion.ready()||Math.abs(host.panelMotion.position()-distance)>2)
                        throw new AssertionError("native finger distance "+host.panelMotion.position());
                    t.log.append("\ninput "+name+" "+js("follow321"));
                }else if(name.equals("scroll")){
                    for(int i=0;i<4;i++)t.swipe(i%2==0?1050:480,i%2==0?480:1050);
                    ok("scroll settled","!drag&&!slide&&current()===qa280.c&&sc.scrollTop>0");
                }else if(name.equals("drawer")){
                    for(int i=0;i<4;i++){
                        boolean opening=i%2==0;
                        int from=opening?62:690,to=opening?720:68;
                        long down=SystemClock.uptimeMillis();
                        t.touch(down,0,from,610);
                        for(int j=1;j<=32;j++){
                            waitMs(14);t.touch(down,2,from+(to-from)*j/32,610);
                        }
                        t.log.append("\ndrawer renderer "+i+" "+js("[nativePanel?.active,slide?.offset]")+" shift "+host.panelMotion.position());
                        t.touch(down,1,to,610);waitMs(340);
                        ok("drawer released "+i,"!slide&&body.classList.contains('drawer')==="+opening);
                    }
                }else{
                    for(int i=0;i<3;i++){
                        t.tapControl("nav [data-a=hub]");waitMs(440);
                        ok("hub "+i,"!!state.hub");
                        t.tapControl("nav [data-a=projects]");waitMs(440);
                        ok("projects "+i,"state.browse&&!state.hub");
                        js("go(42)");waitMs(490);
                    }
                }
                String samples=js("active302=false;stamps302.slice(1).map((v,i)=>+(v-stamps302[i]).toFixed(1))");
                org.json.JSONArray times=new org.json.JSONArray(samples);
                if(times.length()<10)throw new AssertionError("no animation frames");
                t.log.append("\nrAF "+name+" "+samples);
                synchronized(frames){
                    t.log.append("\nwindow "+name+" "+new org.json.JSONArray(frames));
                }
                if(menus){
                    t.log.append("\nshift "+host.panelMotion.position()+" active "+host.panelMotion.ready());
                    if(name.equals("down"))screen(762,true);
                    t.touch(SystemClock.uptimeMillis(),3,300,500);
                }
                waitMs(390);
            }
        }finally{
            t.runOnMainSync(()->host.getWindow().removeOnFrameMetricsAvailableListener(observer));
            worker.quitSafely();
        }
        if(menus){
            drag(".sheetHead",0,162,false);
            ok("native release to closed","!nativePanel&&!body.classList.contains('open')&&!grip");
            js("state.mode='light';theme()");
            tap("#threadMore");waitMs(250);
            ok("light native surface","nativePanel?.active");
            screen(763,true);
            drag(".sheetHead",0,56,true);
            if(Math.abs(host.panelMotion.position())>1)throw new AssertionError("cancel did not settle");
            js("$('#flow').append(document.createTextNode(' '))");
            ok("content change releases surface","!nativePanel&&body.classList.contains('modal')");
            tap(".sheetClose");
            ok("still dismisses","!body.classList.contains('open')");
            return;
        }
        ok("restored controls","$('nav [data-a=home]').getAttribute('aria-current')==='page'&&!$('#stage').inert&&$('#pull span').textContent==='上拉新建对话'");
        ok("frame run retained draft","input.value==='散步清单 · 不应被覆盖'&&!current().pending");
    }

    // Follow the brightest sample across the top arc. Looking at only
    // one pixel row would count the regular staircase of a circle as noise.
    void checkArcs(int id)throws Exception{
        Bitmap image=android.graphics.BitmapFactory.decodeFile(new File(host.getCacheDir(),"panel"+id+".png").getPath());
        try{
            double scale=image.getWidth()/Double.parseDouble(js("innerWidth"));
            for(String name:new String[]{"header .circle","header .tools","#meter","#composer","nav"}){
                org.json.JSONArray r=new org.json.JSONArray(js("(()=>{const e=$("+JSONObject.quote(name)+"),r=e.getBoundingClientRect();return [r.x,r.y,r.width,r.height,parseFloat(getComputedStyle(e).borderRadius)]})()"));
                double radius=Math.min(r.getDouble(4),Math.min(r.getDouble(2),r.getDouble(3))/2)*scale;
                double cy=r.getDouble(1)*scale+radius;
                int worst=0;
                for(int sign:new int[]{-1,1}){
                    double cx=(r.getDouble(0)+(sign==1?r.getDouble(2):0))*scale-sign*radius;
                    int last=-1;
                    for(int i=0;i<radius*.8;i++){
                        int x=(int)Math.round(cx+sign*i);
                        int y=(int)Math.round(cy-Math.sqrt(radius*radius-i*i));
                        int peak=0;
                        for(int dy=-3;dy<=4;dy++){
                            int rgb=image.getPixel(x,y+dy);
                            peak=Math.max(peak,((rgb>>16&255)*54+(rgb>>8&255)*183+(rgb&255)*19)/256);
                        }
                        if(last>=0)worst=Math.max(worst,Math.abs(peak-last));
                        last=peak;
                    }
                }
                t.log.append("\narc "+id+" "+name+" "+worst);
                if(worst>16)throw new AssertionError("rim discontinuity "+name+" "+worst);
            }
        }finally{image.recycle();}
    }
    void edgeProbe()throws Exception{
        js("qa280.drafts();state.skin='glass';state.mode='dark';state.reduceGlass=state.reduceMotion=false;theme();go(null);input.value='';sizeInput();if(!deckOpen)toggleDeck()");
        waitMs(530);
        screen(640,true);checkArcs(640);
        js("state.mode='light';theme()");screen(641,true);checkArcs(641);
        js("state.mode='dark';theme();qa280.history(50);sc.scrollTop=1200");
        waitMs(500);
        js("window.band303=document.createElement('div');band303.style.cssText='position:absolute;inset:0;pointer-events:none;z-index:1;background:repeating-linear-gradient(65deg,#f8a63d 0 32px,#3157da 32px 64px,#39ba9b 64px 96px)';$('#app').append(band303);"+
           "window.testStyle303=document.createElement('style');testStyle303.textContent='#composer.catchLight{background-image:var(--glass)!important}';document.head.append(testStyle303);"+
           "window.act303=(kind,p)=>{const el=$('#composer'),r=el.getBoundingClientRect();el.dispatchEvent(new PointerEvent(kind,{bubbles:true,pointerId:314,isPrimary:true,clientX:r.left+p*r.width,clientY:r.top+.5*r.height}))};"+
           "window.field303=$('#liquid-lens-motion feImage')");
        screen(642,true);
        js("act303('pointerdown',.06)");
        ok("live glass","lens321($('#composer')).includes('liquid-lens-motion')&&!$('nav').classList.contains('liquidMotion')");
        screen(643,true);
        t.log.append("\nleft "+js("[field303.getAttribute('x'),field303.getAttribute('width'),$('#liquid-lens-motion feDisplacementMap').getAttribute('scale'),$('#composer').getBoundingClientRect().toJSON()]"));
        js("window.left303=parseFloat(field303.getAttribute('x'));act303('pointermove',.94)");
        ok("optical center follows press","parseFloat(field303.getAttribute('x'))>left303+15");
        screen(644,true);
        t.log.append("\nright "+js("[field303.getAttribute('x'),field303.getAttribute('width'),$('#liquid-lens-motion feDisplacementMap').getAttribute('scale')]"));
        js("band303.style.backgroundPosition='32px 0'");
        screen(645,true);
        js("act303('pointercancel',.94);band303.style.backgroundPosition='0 0'");
        ok("restored original filter","!$('.liquidMotion')&&lens321($('#composer')).includes('liquid-lens')");
        screen(646,true);
        js("band303.remove();testStyle303.remove();state.reduceMotion=true;updateAppearance();act303('pointerdown',.5)");
        waitMs(220);
        ok("reduced motion","!$('.liquidMotion')&&!$('.catchLight')");
        js("act303('pointerup',.5);state.reduceMotion=false;state.reduceGlass=true;updateAppearance();act303('pointerdown',.5)");
        waitMs(220);
        ok("reduced transparency","!$('.liquidMotion')&&getComputedStyle($('#composer'),'::after').display==='none'");
        js("act303('pointerup',.5);state.reduceGlass=false;updateAppearance();"+
           "window.glide303=false;window.steps303=new Set();window.mo303=new MutationObserver(()=>{glide303||=!!$('#meter.glideLens')&&!!$('header .tools.glideLens');const s=$('#composer').style.getPropertyValue('--scrollLens');if(s)steps303.add(s)});mo303.observe($('#composer'),{attributes:true,attributeFilter:['style']})");
        t.swipe(1050,480);t.swipe(480,1050);
        ok("scroll lens in both directions","[...steps303].some(s=>/scroll--[1-9]/.test(s))&&[...steps303].some(s=>/scroll-[1-9]/.test(s))");
        ok("small lenses glide and recover","glide303&&!$('.glideLens')&&lens321($('#meter')).includes('liquid-lens')&&lens321($('header .tools')).includes('liquid-lens')");
        ok("scroll returns to rest","!$('.liquidMotion')&&!$('#composer').style.getPropertyValue('--scrollLens')");
        js("mo303.disconnect()");
    }
    void sheetFade()throws Exception{
        js("qa280.drafts();state.skin='glass';state.reduceMotion=state.reduceGlass=false;state.mode='dark';theme();go(null);"+
           "window.fx304=$('#sheetLens');window.alpha304=n=>Number(getComputedStyle(n).opacity);"+
           "window.trace304=[];for(const type of ['transitionstart','transitionend'])sheet.addEventListener(type,e=>{if(e.target===sheet&&e.propertyName==='opacity'){let a=trace304;requestAnimationFrame(function sample(){let v=alpha304(sheet);a.push(v);if(a.length<50&&e.type==='transitionstart'&&v!==Number(body.classList.contains('modal')))requestAnimationFrame(sample)})}})");
        waitMs(460);
        js("morePanel()");waitMs(450);
        ok("more sheet fades in","$('#sheetTitle').textContent==='更多'&&alpha304(sheet)===1&&trace304.some(a=>a>0&&a<1)");
        screen(650);
        org.json.JSONArray rect=new org.json.JSONArray(js("(()=>{const r=sheet.getBoundingClientRect();return [r.x+r.width*.5,r.y+18,r.height]})()"));
        int x=(int)Math.round(rect.getDouble(0)*density),y=(int)Math.round(rect.getDouble(1)*density),h=(int)Math.round(rect.getDouble(2)*density);
        long start=SystemClock.uptimeMillis();
        t.touch(start,0,x,y);
        int last=0,id=651;
        for(int pct:new int[]{25,50,76,50,8}){
            for(int j=1;j<=8;j++){
                waitMs(17);
                t.touch(start,2,x,y+h*(last*8+(pct-last)*j)/800);
            }
            waitMs(145);
            double p=1-pct/100.0,expected=p*p*(3-2*p);
            double actual=Double.parseDouble(js("alpha304(sheet)"));
            if(Math.abs(actual-expected)>.035)throw new AssertionError("position "+pct+" opacity "+actual);
            t.log.append("\nsheet "+pct+"% "+actual);
            ok("lens and shade "+pct,"grip&&body.classList.contains('dragSheet')&&Math.abs(alpha304(fx304)-alpha304(sheet))<.005&&Math.abs(alpha304(shade)-alpha304(sheet))<.005&&Math.abs(sheet.getBoundingClientRect().top-fx304.getBoundingClientRect().top)<1&&getComputedStyle(sheet).maskImage.includes('gradient')");
            screen(id++);
            if(Math.abs(actual-Double.parseDouble(js("alpha304(sheet)")))>.005)throw new AssertionError("drift at rest");
            last=pct;
        }
        t.touch(start,3,x,y+h*last/100);
        waitMs(435);
        ok("cancel restores all layers","!grip&&alpha304(sheet)===1&&alpha304(fx304)===1&&alpha304(shade)===1");
        js("trace304=[]");
        tap(".sheetClose");
        ok("fade out and release hit testing","alpha304(sheet)===0&&alpha304(fx304)===0&&getComputedStyle(sheet).visibility==='hidden'&&getComputedStyle(sheet).pointerEvents==='none'&&trace304.some(a=>a>0&&a<1)");
        js("state.mode='light';theme()");
        js("morePanel()");waitMs(450);
        tap("#sheet [data-a=preferences]");
        ok("settings visible","$('#sheetTitle').textContent==='设置'&&alpha304(sheet)===1");
        drag(".sheetHead",0,176,false);
        ok("settings swipe dismissed","!body.classList.contains('modal')&&alpha304(sheet)===0&&alpha304(fx304)===0");
        js("state.reduceMotion=true;updateAppearance();morePanel()");
        ok("reduced motion opens directly","alpha304(sheet)===1&&!sheet.getAnimations().length");
        js("closePanel()");
        ok("reduced motion closes directly","alpha304(sheet)===0&&!sheet.getAnimations().length");
    }
    void tour(int start)throws Exception{
        js("go(null)");waitMs(500);screen(start);
        js("go(42)");screen(start+1);
        tap("header [data-a=menu]");screen(start+2);
        js("closePanel();preferences()");screen(start+3);
        js("settings()");screen(start+4);
        js("closePanel();state.mode='light';theme()");screen(start+5);
        resize(320,540,125);screen(start+6);
        js("drawer()");screen(start+7);
    }
}
