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
    void screen(int id)throws Exception{
        waitMs(380);
        if(!t.w.hasWindowFocus())throw new AssertionError("QA out of focus");
        int width=t.w.getWidth(),height=t.w.getHeight();
        Bitmap bitmap=Bitmap.createBitmap(360,height*360/width,Bitmap.Config.ARGB_8888);
        ArrayBlockingQueue<Integer> result=new ArrayBlockingQueue<>(1);
        try{
            t.runOnMainSync(()->{
                int[] xy=new int[2];
                t.w.getLocationInWindow(xy);
                android.graphics.Rect r=new android.graphics.Rect(xy[0],xy[1],xy[0]+width,xy[1]+height);
                PixelCopy.request(host.getWindow(),r,bitmap,result::offer,new Handler(Looper.getMainLooper()));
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
        ok("synthetic workspace","window.qa280&&proj().name==='拾光手记'");
        try{switch(t.part){
        case "uxGlass": js("settings()");tap("[data-a=\"skin:glass\"]");ok("glass palette","body.dataset.skin==='glass'");tour(510);break;
        case "uxGestures": gestures();break;
        case "uxDirectory": directory();break;
        case "uxExport": exportFile();break;
        case "uxFiles": files();break;
        case "uxWalk": readingCycles(40);break;
        case "uxProbe": readingCycles(3);break;
        case "uxDrafts": drafts();break;
        case "uxPersist": persist();break;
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
        ok("jump to precise code","$('.located').dataset.turn==='r9'&&$('.located pre').getBoundingClientRect().top<sc.getBoundingClientRect().bottom&&CSS.highlights.has('found-text')");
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
            if(!store.edit().putString("state",old).commit())throw new AssertionError("QA restore");
        }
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
