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
    String cwd,part,videoName,reviewSha;
    public void onCreate(Bundle args){
        reviewSha=args.getString("reviewSha");videoName=args.getString("video");cwd=args.getString("cwd");part=args.getString("part","smoke");start();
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
            runOnMainSync(()->w.setKeepScreenOn(true));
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
            else if(part.startsWith("uxAudit"))audit271();
            else if(part.equals("uxResidentExit"))new Experience(this,a).residentExit();
            else if(part.startsWith("ux"))new Experience(this,a).run();
            else if(part.equals("native271"))native271(a);
            else if(part.equals("smooth277"))downloaded274(a);
            else if(part.equals("downloaded274"))downloaded274(a);
            else if(part.equals("video271"))video271(a);
            else if(part.equals("pickers271"))pickers271(a);
            else if(part.equals("code272"))code272(a);
            else if(part.equals("shared272"))shared272(a);
            else if(part.equals("files272"))files272(a);
            else if(part.equals("widget272"))widget272(a);
            else if(part.equals("previews271"))previews271(a);
            else if(part.equals("gif271"))gif271(a);
            else if(part.equals("split271")||part.equals("lower271")){try{split271(a);}finally{runOnMainSync(SplitPeer::leave);}}
            else if(part.startsWith("audit"))audit271();
            else if ("probe27".equals(part)){
                log.append("\nWebView capabilities "+js("JSON.stringify({blur:CSS.supports('backdrop-filter','blur(16px)'),mask:CSS.supports('mask-image','linear-gradient(black,transparent)'),spring:CSS.supports('transition-timing-function','linear(0,1.1,1)'),webgl2:!!document.createElement('canvas').getContext('webgl2'),touch:navigator.maxTouchPoints,animations:!!Element.prototype.animate,transitions:!!document.startViewTransition})"));
                js("window.frames27=[];requestAnimationFrame(function sample(t){frames27.push(t);if(frames27.length<121)requestAnimationFrame(sample)})");
                check("frames sampled","frames27.length>=121",6000);
                log.append("\nIdle frames per second "+js("Math.round(120000/(frames27.at(-1)-frames27[0]))"));
            }
            else if ("git27".equals(part))git27();
            else if ("recall27".equals(part)) recall27();
            else if ("timer27".equals(part)) timer27();
            else if ("camera27".equals(part))camera27(a);
            else if ("backup27".equals(part))backup27(a);
            else if ("media27".equals(part)) media27();
            else if ("desk27".equals(part)) desk27();
            else if ("long27".equals(part)) long27();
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
        } catch(Throwable t){
            log.append("\nFAIL ").append(t.toString());
            if(part.equals("downloaded274")){
                log.append("\nstate "+VideoPipe.qaFailure+" resumed="+VideoPipe.reconnected+" read="+VideoPipe.bytesRead);
                for(StackTraceElement element:t.getStackTrace())log.append("\n "+element);
            }
        }
        Bundle result=new Bundle();result.putString("stream",log.toString()+"\n");finish(ok?-1:0,result);
    }

    // QA only. Resolve DOM hit targets, then send down/up through Android's input dispatcher.
    void testData271()throws Exception{
        try(java.io.InputStream f=getTargetContext().getAssets().open("ui271.js")){
            js(new String(f.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
        }
        js("theme();go(42)");
        SystemClock.sleep(500);
    }
    boolean sheetFocus(MainActivity a){
        return a.sheet!=null&&a.sheet.isShowing()&&a.sheet.getWindow().getDecorView().hasWindowFocus();
    }
    void inspectSheet(MainActivity a,int number)throws Exception{
        SystemClock.sleep(550);
        if(!sheetFocus(a))throw new AssertionError("missing sheet "+number);
        capturePanel(number);
        sendKeyDownUpSync(4);SystemClock.sleep(500);
        if(!w.hasWindowFocus())throw new AssertionError("dismiss "+number);
        log.append("\nPASS native sheet "+number);
    }
    void tapNative(MainActivity a,String label)throws Exception{
        android.view.accessibility.AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();
        if(!sheetFocus(a)||root==null)throw new AssertionError("sheet focus");
        android.graphics.Rect rect=new android.graphics.Rect();
        root.findAccessibilityNodeInfosByText(label).get(0).getBoundsInScreen(rect);
        long t=SystemClock.uptimeMillis();
        for(int action:new int[]{0,1}){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,rect.centerX(),rect.centerY(),0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            try{getUiAutomation().injectInputEvent(e,true);}finally{e.recycle();}
            SystemClock.sleep(66);
        }
        log.append("\nPASS tap "+label);
    }
    void native271(MainActivity a)throws Exception{
        testData271();
        int number=290;
        for(String skin:new String[]{"codex","ink","pixel"}){
            for(String mode:new String[]{"dark","light"}){
                js("state.skin='"+skin+"';state.mode='"+mode+"';theme();PixelDevice.diagram('flowchart TD\\nA[选择项目]-->B{有草稿吗？}\\nB-->|有|C[继续编辑]\\nB-->|无|D[新建对话]')");
                SystemClock.sleep(1300);verifyGraph();
                if(a.darkMode!=mode.equals("dark"))throw new AssertionError("appearance "+mode);
                WebView primary=w;w=Viewer.inspect;
                check("theme "+skin+" "+mode,"document.documentElement.style.colorScheme==='"+mode+"'&&document.querySelectorAll('#chart .node').length===4",2500);
                w=primary;inspectSheet(a,number++);
            }
        }
        js("state.skin='codex';state.mode='dark';theme();PixelDevice.rootInfo()");
        inspectSheet(a,296);
        js("backupList()");
        check("snapshot available","$('#backupList [data-do=restore0]')",2000);
        SystemClock.sleep(520);tapControl("#backupList [data-do=restore0]");inspectSheet(a,297);
        js("closePanel()");
        java.io.File dir=Outputs.directory(a);dir.mkdirs();
        java.io.File file=new java.io.File(dir,java.util.UUID.randomUUID()+".wav");
        int bytes=16000*6;
        java.nio.ByteBuffer buf=java.nio.ByteBuffer.allocate(44+bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        buf.put("RIFF".getBytes()).putInt(bytes+36).put("WAVEfmt ".getBytes()).putInt(16).putShort((short)1)
            .putShort((short)1).putInt(8000).putInt(16000).putShort((short)2).putShort((short)16).put("data".getBytes()).putInt(bytes);
        java.nio.file.Files.write(file.toPath(),buf.array());
        android.net.Uri uri=new android.net.Uri.Builder().scheme("content").authority(a.getPackageName()+".outputs").appendPath(file.getName()).build();
        runOnMainSync(()->Outputs.play(a,uri,"静音测试.wav"));
        SystemClock.sleep(1000);tapNative(a,"暂停");SystemClock.sleep(450);tapNative(a,"播放");inspectSheet(a,298);
        js("editDocument(proj(),'test.md',{text:'原文'});$('.sourceEditor').value='编辑中'");
        runOnMainSync(()->a.onNewIntent(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"模拟分享")));
        check("share keeps editor","deferredLaunch&&$('.sourceEditor').value==='编辑中'",1800);
        js("navigateBack();navigateBack()");
        check("Back keeps document","$('.sourceEditor').value==='编辑中'",1700);
        js("$('.sourceEditor').value='原文';navigateBack()");
        check("share destination","body.classList.contains('modal')&&$('#sheet [data-a=into]')",2500);
        SystemClock.sleep(500);tapControl("#sheet [data-a=into]");
        check("shared text in draft","input.value.includes('模拟分享')",2500);
    }
    // Generate a short muted color clip on-device. No external media is needed.
    android.widget.SeekBar videoTrack(android.view.View view){
        if(view instanceof android.widget.SeekBar)return (android.widget.SeekBar)view;
        if(view instanceof android.view.ViewGroup){
            android.view.ViewGroup group=(android.view.ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++){
                android.widget.SeekBar found=videoTrack(group.getChildAt(i));
                if(found!=null)return found;
            }
        }
        return null;
    }
    void downloaded274(MainActivity a)throws Exception{
        if(videoName==null||!videoName.matches("[A-Za-z0-9_.-]+\\.mp4"))throw new AssertionError("test filename");
        String rel="Download/"+videoName,absolute="/storage/emulated/0/"+rel;
        js("window.real274=rpc");testData271();
        js("rpc=real274;proj().cwd="+JSONObject.quote(cwd)+";current().messages[0].a="+JSONObject.quote("保存位置：\u0060"+rel+"\u0060")+";paint(current())");
        check("relative link and file card","$('.reply [data-local]')&&$('.chatFile')",1800);
        long start=SystemClock.elapsedRealtime();
        press272(".chatFile");
        check("actual file and directory paths","$('.filePeek details button')?.dataset.path==="+JSONObject.quote(absolute)+"&&$('.filePeek details div:last-child button')?.dataset.path==='/storage/emulated/0/Download'",5200);
        long timeout=start+51000;
        while(SystemClock.elapsedRealtime()<timeout&&(!Outputs.rendered274||Outputs.qaVideo==null||!Outputs.qaVideo.isPlaying()))SystemClock.sleep(85);
        android.widget.VideoView v=Outputs.qaVideo;
        if(!Outputs.rendered274||v==null||!v.isPlaying())throw new AssertionError("no rendered frame, sheet="+sheetFocus(a)+" player="+(v!=null)+" error="+VideoPipe.qaFailure+" toast="+js("$('#toast').textContent"));
        int duration=v.getDuration(),pos=v.getCurrentPosition();
        log.append("\nPASS first frame ms="+(SystemClock.elapsedRealtime()-start)+" duration="+duration+" size="+v.getWidth()+"x"+v.getHeight());
        long progressEnd=SystemClock.elapsedRealtime()+2400;
        while(v.getCurrentPosition()<=pos+300&&SystemClock.elapsedRealtime()<progressEnd)SystemClock.sleep(75);
        if(v.getCurrentPosition()<=pos+300||a.sheet==null||!a.sheet.isShowing()||duration<2500)throw new AssertionError("progress");
        log.append("\nPASS playing position "+pos+" -> "+v.getCurrentPosition());
        if(part.equals("smooth277")){
            SystemClock.sleep(1100);
            final long started=SystemClock.elapsedRealtime();
            int initial=v.getCurrentPosition();
            VideoPipe.slow=VideoPipe.waited=VideoPipe.peak=VideoPipe.reads=0;
            long base=VideoPipe.bytesRead;
            SystemClock.sleep(24000);
            int delta=v.getCurrentPosition()-initial;
            log.append("\nwindow "+started+" "+SystemClock.elapsedRealtime()+" advanced="+delta+
                 " reads="+VideoPipe.reads+" over16ms="+VideoPipe.slow+" totalWaitMs="+VideoPipe.waited+
                 " maxMs="+VideoPipe.peak+" transferred="+(VideoPipe.bytesRead-base)+" "+VideoPipe.qaFailure);
            if(!v.isPlaying()||delta<22500)throw new AssertionError("playback interrupted");
            log.append("\nPASS sustained playback");
            runOnMainSync(()->a.sheet.dismiss());
            return;
        }
        runOnMainSync(()->Outputs.controls274.show(4000));
        SystemClock.sleep(240);
        android.widget.SeekBar bar=videoTrack(Outputs.controls274);
        if(bar==null||bar.getWidth()==0)throw new AssertionError("no seek bar");
        long t=SystemClock.uptimeMillis();
        for(int i=0;i<=6;i++){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),i==0?0:i==6?1:2,
                bar.getWidth()*(0.2f+0.05f*i),bar.getHeight()/2f,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            runOnMainSync(()->bar.dispatchTouchEvent(e));e.recycle();SystemClock.sleep(40);
        }
        long until=SystemClock.elapsedRealtime()+8500;
        while(SystemClock.elapsedRealtime()<until&&(!Outputs.seek274||v.getCurrentPosition()<duration/2-1700))SystemClock.sleep(90);
        int after=v.getCurrentPosition();
        while(SystemClock.elapsedRealtime()<until&&v.getCurrentPosition()<after+450)SystemClock.sleep(100);
        if(!Outputs.seek274||!v.isPlaying()||after<duration/2-1700||v.getCurrentPosition()<after+400)
            throw new AssertionError("seek "+after+" -> "+v.getCurrentPosition()+" complete="+Outputs.seek274+" playing="+v.isPlaying());
        log.append("\nPASS drag, seek complete and continued playback "+after+" -> "+v.getCurrentPosition());
        if(duration>=60000){
            VideoPipe.dropOnce=true;
            int position=v.getCurrentPosition();
            final int[] state=new int[3];
            long began=SystemClock.elapsedRealtime(),last=began,longest=0;
            int previous=position;
            while(SystemClock.elapsedRealtime()-began<20000){
                SystemClock.sleep(200);
                runOnMainSync(()->{
                    state[0]=v.getCurrentPosition();
                    state[1]=v.isPlaying()?1:0;
                    state[2]=a.sheet==null?0:a.sheet.isShowing()?1:2;
                });
                int now=state[0];
                if(state[2]!=1||state[1]==0){
                    SystemClock.sleep(250);
                    throw new AssertionError("halted at="+previous+" after "+(SystemClock.elapsedRealtime()-began)+"ms running="+state[1]+" showing="+state[2]+" dialog="+(a.sheet!=null)+" focus="+w.hasWindowFocus()+" read="+VideoPipe.bytesRead+" "+VideoPipe.qaFailure);
                }
                if(now>previous){
                    long tick=SystemClock.elapsedRealtime();
                    longest=Math.max(longest,tick-last);last=tick;previous=now;
                }
            }
            int delta=v.getCurrentPosition()-position;
            if(!v.isPlaying()||delta<18500||longest>1500)throw new AssertionError("gap="+longest+" elapsed="+delta);
            if(!VideoPipe.reconnected)throw new AssertionError("no reconnect");
            log.append("\nPASS injected disconnect, same-file reconnect");
            log.append("\nPASS sustained playback advanced="+delta+"ms max observed interval="+longest+"ms");
        }
        log.append("\nVideo bytes read="+VideoPipe.bytesRead+" end="+VideoPipe.furthest+" size="+VideoPipe.total);
        if(VideoPipe.total>536870912L&&VideoPipe.bytesRead>=VideoPipe.total)throw new AssertionError("whole video transferred");
        if(videoName.startsWith("PC-QA-275-sparse-")&&VideoPipe.furthest<=4294967296L)throw new AssertionError("64 bit seek");
        runOnMainSync(()->a.sheet.dismiss());SystemClock.sleep(580);
        if(sheetFocus(a)||VideoPipe.activeForTest()!=0)throw new AssertionError("release");
        log.append("\nPASS closed and released video");
        js("$('.reply [data-local]').scrollIntoView({block:'center'})");
        SystemClock.sleep(350);tapControl(".reply [data-local]");
        long retry=SystemClock.elapsedRealtime()+5000;
        while(a.sheet==null&&SystemClock.elapsedRealtime()<retry)SystemClock.sleep(30);
        if(a.sheet==null)throw new AssertionError("inline retry");
        runOnMainSync(()->a.sheet.dismiss());
        SystemClock.sleep(1350);
        if(a.sheet!=null||VideoPipe.activeForTest()!=0)throw new AssertionError("cancel playback");
        log.append("\nPASS inline link retry and cancel");
        check("no page errors","!errors271.length",900);
    }
    // Send input only to this dialog. A system notification can overlay the top edge.
    void tapPlayer(String label)throws Exception{
        VideoPlayer stage=Outputs.controls274;
        int[] xy=new int[2];
        runOnMainSync(()->{
            java.util.ArrayList<android.view.View> matches=new java.util.ArrayList<>();
            stage.findViewsWithText(matches,label,android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
            for(android.view.View item:matches){
                if(label.contentEquals(item.getContentDescription())){
                    android.graphics.Rect r=new android.graphics.Rect(0,0,item.getWidth(),item.getHeight());
                    stage.offsetDescendantRectToMyCoords(item,r);
                    xy[0]=r.centerX();xy[1]=r.centerY();
                }
            }
        });
        if(xy[0]<1||xy[1]<1)throw new AssertionError("missing "+label);
        long t=SystemClock.uptimeMillis();
        for(int action:new int[]{0,1}){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,xy[0],xy[1],0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            runOnMainSync(()->stage.dispatchTouchEvent(e));e.recycle();SystemClock.sleep(72);
        }
        log.append("\nPASS player control "+label);
    }
    void video271(MainActivity a)throws Exception{
        testData271();
        java.io.File dir=Outputs.directory(a);dir.mkdirs();
        java.io.File file=new java.io.File(dir,java.util.UUID.randomUUID()+".mp4");
        android.media.MediaFormat format=android.media.MediaFormat.createVideoFormat("video/avc",320,240);
        format.setInteger("bitrate",200000);format.setInteger("frame-rate",10);format.setInteger("i-frame-interval",1);
        format.setInteger("color-format",android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        android.media.MediaCodec codec=android.media.MediaCodec.createEncoderByType("video/avc");
        android.media.MediaMuxer mux=new android.media.MediaMuxer(file.getPath(),0);
        try{
            codec.configure(format,null,null,1);codec.start();
            android.media.MediaCodec.BufferInfo info=new android.media.MediaCodec.BufferInfo();
            int index=0,track=-1;
            long limit=SystemClock.elapsedRealtime()+10000;
            while(SystemClock.elapsedRealtime()<limit){
                int slot=index<=50?codec.dequeueInputBuffer(5000):-1;
                if(slot>=0){
                    java.nio.ByteBuffer buffer=codec.getInputBuffer(slot);
                    byte[] bytes=new byte[320*240*3/2];
                    java.util.Arrays.fill(bytes,(byte)128);
                    java.util.Arrays.fill(bytes,0,320*240,(byte)(65+index*3));
                    buffer.put(bytes);
                    codec.queueInputBuffer(slot,0,bytes.length,index*100000L,index==50?4:0);index++;
                }
                int out=codec.dequeueOutputBuffer(info,5000);
                if(out==-2){track=mux.addTrack(codec.getOutputFormat());mux.start();}
                if(out>=0){
                    if((info.flags&2)==0&&info.size>0)mux.writeSampleData(track,codec.getOutputBuffer(out),info);
                    codec.releaseOutputBuffer(out,false);
                    if((info.flags&4)!=0)break;
                }
            }
            mux.stop();
        }finally{codec.release();mux.release();}
        java.nio.file.Files.copy(file.toPath(),new java.io.File(a.getCacheDir(),"sample272.mp4").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        android.net.Uri uri=new android.net.Uri.Builder().scheme("content").authority(a.getPackageName()+".outputs").appendPath(file.getName()).build();
        runOnMainSync(()->Outputs.play(a,uri,"视频验收.mp4"));
        SystemClock.sleep(1200);
        if(!sheetFocus(a)||Outputs.qaVideo==null||!Outputs.qaVideo.isPlaying()||Outputs.qaVideo.getCurrentPosition()<100)
            throw new AssertionError("video playback");
        log.append("\nPASS silent MP4 playback");
        tapPlayer("暂停");SystemClock.sleep(380);
        int pos=Outputs.qaVideo.getCurrentPosition();
        SystemClock.sleep(400);
        if(Outputs.qaVideo.isPlaying()||Math.abs(Outputs.qaVideo.getCurrentPosition()-pos)>120)throw new AssertionError("pause control");
        log.append("\nPASS pause button holds position");
        int normal=Outputs.controls274.getHeight();
        tapPlayer("全屏");SystemClock.sleep(380);
        if(!Outputs.controls274.large||Outputs.controls274.getHeight()<=normal)throw new AssertionError("expand");
        tapPlayer("退出全屏");SystemClock.sleep(380);
        for(int n=0;n<8&&Math.abs(Outputs.controls274.getHeight()-normal)>2;n++)SystemClock.sleep(100);
        if(Outputs.controls274.large||Math.abs(Outputs.controls274.getHeight()-normal)>2)
            throw new AssertionError("collapse full="+Outputs.controls274.large+" height="+Outputs.controls274.getHeight()+" expected="+normal);
        log.append("\nPASS expand and collapse");
        tapPlayer("后退十秒");SystemClock.sleep(380);
        tapPlayer("播放");SystemClock.sleep(3360);
        if(!Outputs.qaVideo.isPlaying()||Outputs.controls274.getChildAt(2).isShown())throw new AssertionError("hide");
        log.append("\nPASS auto hide");
        android.view.View stage=Outputs.controls274;
        long t=SystemClock.uptimeMillis();
        for(int action:new int[]{0,1}){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,stage.getWidth()/2f,stage.getHeight()/2f,0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            runOnMainSync(()->stage.dispatchTouchEvent(e));e.recycle();SystemClock.sleep(80);
        }
        SystemClock.sleep(220);
        if(!stage.isShown()||!Outputs.controls274.getChildAt(2).isShown())throw new AssertionError("reveal controls");
        log.append("\nPASS tap to reveal");
        tapPlayer("关闭");SystemClock.sleep(400);
        if(a.sheet!=null)throw new AssertionError("close player");
        log.append("\nPASS close player");
    }
    // Only verify that an external picker opens and can be cancelled. Never read its entries.
    void cancelPicker(String selector,String label,String allowed)throws Exception{
        js("$("+JSONObject.quote(selector)+").scrollIntoView({block:'center'})");
        SystemClock.sleep(480);tapVisibleButton(selector);SystemClock.sleep(1400);
        if(w.hasWindowFocus())throw new AssertionError(label+" not launched");
        for(int n=0;n<4&&!w.hasWindowFocus();n++){
            android.view.accessibility.AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();
            if(root==null||!root.getPackageName().toString().matches(allowed))throw new AssertionError(label+" unexpected foreground");
            sendKeyDownUpSync(4);SystemClock.sleep(830);
        }
        if(!w.hasWindowFocus())throw new AssertionError(label+" not cancelled");
        log.append("\nPASS "+label+" launch and cancel");
    }
    void pickers271(MainActivity a)throws Exception{
        testData271();
        String documents="com\\.(google\\.)?android\\.documentsui";
        js("showHub()");
        cancelPicker("#tiles [data-index='2']","Images",documents);
        check("images cancelled","!choice",2500);
        js("attachments()");
        cancelPicker("#attach [data-a=file]","files",documents);
        check("files cancelled","!choice",2500);
        js("backupList()");
        cancelPicker("#sheet [data-do=load]","backup import",documents);
        cancelPicker("#sheet [data-do=export0]","backup export",documents);
        js("closePanel();attachments()");
        cancelPicker("#attach [data-a=group]","references","local.pixelagent.photolink");
        check("references cancelled","!choice",2500);
        js("attachments()");
        cancelPicker("#attach [data-a=camera]","camera","com\\.google\\.android\\.GoogleCamera|com\\.android\\.camera2");
        check("camera cancelled","!choice",2500);
    }
    void press272(String selector)throws Exception{
        js("$("+JSONObject.quote(selector)+").scrollIntoView({block:'center'})");
        SystemClock.sleep(450);tapControl(selector);SystemClock.sleep(340);
    }
    // Never execute the old report. Run the synthetic 2.7.2 fixture only when it matches the expected content.
    void shared272(MainActivity a)throws Exception{
        js("window.real272=rpc");testData271();
        js("rpc=real272;proj().cwd="+JSONObject.quote(cwd)+";current().messages[0].a='已保存至 /sdcard/Download/Pixel-Codex-2.7.1-UI.html';paint(current())");
        press272(".chatFile");
        check("shared storage multi chunk HTML","$('.fileBody [data-web=run]')&&$('.fileBody pre').textContent.length>390000&&!livePreview",16000);
        check("resolved shared file and directory","$('.filePeek details div:last-child button').dataset.path==='/storage/emulated/0/Download'&&$('.filePeek details button').dataset.path==='/storage/emulated/0/Download/Pixel-Codex-2.7.1-UI.html'",1200);
        js("current().messages[0].a='/sdcard/Download/Pixel-Codex-2.7.2-UI.html';paint(current())");
        press272(".chatFile");
        check("new HTML file","$('.fileBody [data-web=run]')&&$('.fileBody pre').textContent.includes('聊天预览 · 真机实测')",10000);
        String result=js("$('.fileBody pre').textContent");
        String source=(String)new org.json.JSONTokener(result).nextValue();
        StringBuilder hex=new StringBuilder();
        for(byte b:java.security.MessageDigest.getInstance("SHA-256").digest(source.getBytes("UTF-8")))hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
        if(!hex.toString().equals("7cfd5e215640a18663e4b3ae00da247639f61d46927f5b2f7f57b1b48629e419"))throw new AssertionError("unexpected report");
        press272(".fileBody [data-web=run]");
        check("large HTML interactive","livePreview?.state==='ready'",6000);
        click272("自动换行",a.getPackageName());
        find272("只切换当前代码块",a.getPackageName(),5000);
        log.append("\nPASS local Download report interaction");
    }
    void files272(MainActivity a)throws Exception{
        js("window.real272=rpc");testData271();
        String prefix="preview272/";
        StringBuilder text=new StringBuilder("已保存到本机\n");
        for(String path:new String[]{"图 1.png","图 2.png","movie.mp4","sample.html","sample.md","other.xyz","missing.jpg","图 2.png"})
            text.append("\n- [").append(path).append("](<").append(prefix).append(path).append(">)");
        js("rpc=real272;proj().cwd="+JSONObject.quote(cwd)+";current().messages[0].a="+JSONObject.quote(text.toString())+";paint(current())");
        check("7 unique local files","flow.querySelectorAll('.chatFile').length===7",2500);
        press272("[data-album]");
        check("two images and broken neighbor","$('.album')?.querySelectorAll('img').length===2&&$('.album').textContent.includes('不可用')",6500);
        capturePanel(420);
        press272(".album img");
        check("full image","$('#photoStage img')?.naturalWidth>0",2000);
        js("closePanel()");SystemClock.sleep(400);
        press272("[data-album]");
        press272(".chatFile[data-preview$='xyz']");
        check("unsupported shows both paths","$('.filePeek details').open&&$('.filePeek [data-path]').dataset.path===proj().cwd+'/preview272/other.xyz'&&$('.filePeek details div:last-child button').dataset.path===proj().cwd+'/preview272'",1800);
        capturePanel(421);
        press272(".chatFile[data-preview$='jpg']");
        check("missing path fallback","$('.filePeek details').open&&$('.filePeek [data-path]').dataset.path.endsWith('/missing.jpg')",4000);
        press272(".chatFile[data-preview$='md']");
        check("local Markdown","$('.fileBody h2')?.textContent==='测试标题'",4200);
        press272(".chatFile[data-preview$='html']");
        check("local HTML controls","$('.fileBody [data-web=run]')&&$('.fileBody pre').textContent.includes('script')",4000);
        check("only path buttons copy","!$('.fileBody').closest('[data-path]')&&$('.filePeek').querySelectorAll('button[data-path]').length===2",1000);
        press272(".fileBody [data-code=wrap]");
        check("local source wraps on demand","$('.fileBody pre').classList.contains('wrapped')",1400);
        press272(".fileBody [data-web=run]");
        check("local HTML run","livePreview?.state==='ready'",5000);
        find272("交互文件",a.getPackageName(),2600);
        press272("[data-web=stop]");
        press272(".chatFile[data-preview$='mp4']");
        long end=SystemClock.elapsedRealtime()+7500;
        while(SystemClock.elapsedRealtime()<end&&(Outputs.qaVideo==null||!sheetFocus(a)||!Outputs.qaVideo.isPlaying()||Outputs.qaVideo.getCurrentPosition()<100))SystemClock.sleep(180);
        if(!sheetFocus(a)||Outputs.qaVideo==null||!Outputs.qaVideo.isPlaying())throw new AssertionError("video from group");
        log.append("\nPASS mixed file group plays real MP4");
        runOnMainSync(()->a.sheet.dismiss());
        SystemClock.sleep(500);
        js("window.oldRpc272=rpc;rpc=(op,d)=>oldRpc272(op,{...d,path:'preview272/图 1.png'});"+
           "current().messages[0].a=Array.from({length:9},(_,i)=>'[图片](preview272/'+i+'.png)').join(' ');paint(current())");
        press272("[data-album]");
        check("first six thumbnails","$('.album .morePics')&&$('.album').querySelectorAll('img').length===6",7000);
        press272(".album .morePics");
        check("next three thumbnails","!$('.album .morePics')&&$('.album').querySelectorAll('img').length===9",6000);
        js("rpc=oldRpc272");
        js("current().messages[0].a='[大文件](preview272/large.png)';paint(current())");
        press272(".chatFile");
        end=SystemClock.elapsedRealtime()+15000;
        while(SystemClock.elapsedRealtime()<end&&(Viewer.inspect==null||!sheetFocus(a)))SystemClock.sleep(175);
        if(!sheetFocus(a)||Viewer.inspect==null)throw new AssertionError("large image dialog");
        find272("大图预览",a.getPackageName(),5500);
        inspectSheet(a,422);
        log.append("\nPASS large image decoder");
        SystemClock.sleep(400);check("no page errors","!errors271.length",900);
    }
    void code272(MainActivity a)throws Exception{
        testData271();
        String raw="    const 结果 = \"https://example.invalid/"+"a".repeat(90)+"\";   \n\t// 缩进\n";
        js("window.raw272="+JSONObject.quote(raw)+";window.c272=current();window.m272=c272.messages[0];"+
           "m272.a='~~~js\\n'+raw272+'~~~\\n\\n~~~mermaid\\nflowchart LR\\nA-->B\\n~~~';m272.steps=[];"+
           "window.block272=()=>$('.snippet pre');window.wrap272=()=>$('.snippet [data-code=wrap]');"+
           "paint(c272);sc.scrollTop=0");
        check("two distinct controls","flow.querySelectorAll('[data-code=wrap]').length===2",2000);
        for(int i=0;i<2;i++){
            if(i==1){
                runOnMainSync(()->{
                    android.view.ViewGroup.LayoutParams p=w.getLayoutParams();
                    p.width=Math.round(320*w.getResources().getDisplayMetrics().density);
                    w.setLayoutParams(p);w.getSettings().setTextZoom(125);
                });
                js("state.mode='light';theme()");
                SystemClock.sleep(500);
            }
            js("wrap272().scrollIntoView({block:'center'})");
            SystemClock.sleep(400);
            log.append("\nLayout "+js("[innerWidth,block272().scrollWidth,block272().clientWidth,block272().offsetHeight]"));
            check("horizontal default","block272().scrollWidth>block272().clientWidth&&wrap272().ariaPressed==='false'&&flow.scrollWidth<=flow.clientWidth+1",1800);
            tapControl(".snippet [data-code=wrap]");
            check("width fit and toolbar reachable","[...flow.querySelectorAll('.snippet,.snippet>div,.snippet pre')].every(e=>e.scrollWidth<=e.clientWidth+1)&&wrap272().ariaPressed==='true'",1700);
            js("paint(c272);go(null);go(42);wrap272().scrollIntoView({block:'center'})");
            SystemClock.sleep(480);
            check("wrap held through repaint and switch","wrap272().ariaPressed==='true'&&flow.querySelectorAll('[data-code=wrap][aria-pressed=true]').length===1",1500);
            check("no added characters, highlights retained","block272().textContent===raw272&&block272().querySelector('.hljs-keyword')",1200);
            capturePanel(400+i*2);
            tapControl(".snippet [data-code=wrap]");
            check("only one code block unwrapped","block272().scrollWidth>block272().clientWidth&&wrap272().ariaPressed==='false'&&flow.querySelectorAll('[data-code=wrap][aria-pressed=true]').length===0",1700);
            capturePanel(401+i*2);
            js("c272.running=true;m272.status='inProgress';m272.a+='\\n更新';paint(c272);c272.running=false;m272.status='completed';paint(c272)");
            check("unwrapped at x zero survives streaming","wrap272().ariaPressed==='false'&&!block272().scrollLeft",900);
            js("go(null);go(42);wrap272().scrollIntoView({block:'center'})");
            SystemClock.sleep(450);
            check("unwrapped after switch","wrap272().ariaPressed==='false'",1100);
            tapControl(".snippet [data-code=fold]");
            check("fold while unwrapped","block272().hidden",1200);
            tapControl(".snippet [data-code=wrap]");
            tapControl(".snippet [data-code=fold]");
            check("wrap again after fold","!block272().hidden&&block272().scrollWidth<=block272().clientWidth+1&&block272().textContent===raw272",1500);
            tapControl(".snippet [data-code=wrap]");SystemClock.sleep(300);
        }
        js("m272.a='    '+('z'.repeat(160));paint(c272)");
        check("indented initially horizontal","block272().scrollWidth>block272().clientWidth",1200);
        js("wrap272().click()");
        check("indented code without fence","block272().textContent.includes('zzzzz')&&block272().scrollWidth<=block272().clientWidth+1",1400);
        js("m272.a='~~~html\\n<button>demo</button>\\n~~~\\n\\n<iframe src=\"about:blank\"></iframe>';paint(c272)");
        check("raw HTML never executes in transcript","!flow.querySelector('iframe,pre button')&&block272().textContent.includes('<button>demo')",1200);
    }

    private static final String HTML272="<!doctype html><html lang='zh'><head><meta charset='utf-8'>"+
        "<meta name='viewport' content='width=device-width,initial-scale=1'><title>Pixel QA 272</title>"+
        "<style>body{margin:0;padding:18px;background:#10242b;color:#d5f6ff;font:17px system-ui}h2{margin:0 0 12px}"+
        "button,input{box-sizing:border-box;display:block;width:100%;padding:14px;border-radius:14px;border:none;font:inherit}"+
        "button{background:#76e3cb;color:#051519;margin-bottom:16px}</style></head><body><h2>本机交互验收</h2>"+
        "<button id='b'>准备中</button><input placeholder='输入内容'><p id='v'>25%</p>"+
        "<script>const btn=document.querySelector('button');let n=25;"+
        "btn.textContent=typeof PixelLink==='undefined'&&typeof PixelHTML==='undefined'&&typeof Messages==='undefined'&&typeof PixelDevice==='undefined'&&typeof PixelBackups==='undefined'?'增加进度':'异常';"+
        "btn.onclick=()=>{n+=25;document.querySelector('p').textContent=n+'%';btn.textContent='已完成 '+n+'%'};"+
        "document.querySelector('input').oninput=e=>document.querySelector('p').textContent='反馈 '+e.target.value;</script></body></html>";
    android.view.accessibility.AccessibilityNodeInfo match272(android.view.accessibility.AccessibilityNodeInfo node,String label,int depth){
        if(node==null||depth>35)return null;
        if(node.isVisibleToUser()&&(label.contentEquals(String.valueOf(node.getText()))||label.contentEquals(String.valueOf(node.getContentDescription()))))return node;
        for(int i=0;i<node.getChildCount();i++){
            android.view.accessibility.AccessibilityNodeInfo child=match272(node.getChild(i),label,depth+1);
            if(child!=null)return child;
        }
        return null;
    }
    android.view.accessibility.AccessibilityNodeInfo find272(String label,String pkg,int limit)throws Exception{
        long end=SystemClock.elapsedRealtime()+limit;
        do{
            android.view.accessibility.AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();
            if(root!=null&&pkg.equals(String.valueOf(root.getPackageName()))){
                android.view.accessibility.AccessibilityNodeInfo node=match272(root,label,0);
                if(node!=null)return node;
            }
            SystemClock.sleep(180);
        }while(SystemClock.elapsedRealtime()<end);
        throw new AssertionError("not visible "+label);
    }
    void click272(String label,String pkg)throws Exception{
        android.graphics.Rect r=new android.graphics.Rect();
        find272(label,pkg,12000).getBoundsInScreen(r);

        if(!pkg.equals("com.android.chrome")){
            int[] pos=new int[2];runOnMainSync(()->w.getLocationOnScreen(pos));
            r.offset(-pos[0],-pos[1]);
        }
        long t=SystemClock.uptimeMillis();
        for(int action:new int[]{0,1}){
            MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,r.centerX(),r.centerY(),0);
            e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            try{
                if(pkg.equals("com.android.chrome")){if(!getUiAutomation().injectInputEvent(e,true))throw new AssertionError("Chrome tap refused");}
                else runOnMainSync(()->((android.view.View)w.getParent()).dispatchTouchEvent(e));
            }finally{e.recycle();}
            SystemClock.sleep(70);
        }
    }
    void widget272(MainActivity a)throws Exception{
        testData271();
        String pkg=a.getPackageName();
        js("current().messages[0].a="+JSONObject.quote("### 交互示例\n\n~~~html\n"+HTML272+"\n~~~")+
            ";paint(current());document.querySelector('[data-web=run]').scrollIntoView({block:'center'})");
        SystemClock.sleep(500);
        check("explicit run only","!livePreview&&!!$('[data-web=run]')",1500);
        SystemClock.sleep(650);tapControl("[data-web=run]");
        check("inline ready","livePreview?.state==='ready'",5500);
        SystemClock.sleep(550);
        capturePanel(410);
        click272("增加进度",pkg);SystemClock.sleep(450);capturePanel(412);find272("已完成 50%",pkg,2500);
        log.append("\nPASS real interactive button without app bridges");
        tapControl("[data-web=expand]");
        check("large","livePreview?.full",1500);SystemClock.sleep(450);
        click272("已完成 50%",pkg);find272("已完成 75%",pkg,2500);
        capturePanel(411);
        sendKeyDownUpSync(4);SystemClock.sleep(500);
        check("return inline","livePreview&&!livePreview.full",1900);
        js("paint(current())");SystemClock.sleep(300);
        find272("已完成 75%",pkg,2000);
        log.append("\nPASS held state through resize and repaint");
        tapControl("[data-web=reload]");SystemClock.sleep(600);
        find272("增加进度",pkg,2500);
        tapControl("[data-web=stop]");SystemClock.sleep(500);
        check("source restored","!livePreview&&$('.snippet pre').offsetHeight>0",2200);
        if(a.html.child!=null)throw new AssertionError("viewer not released");
        js("$('[data-web=chrome]').scrollIntoView({block:'center'})");SystemClock.sleep(350);
        tapControl("[data-web=chrome]");
        try{
            SystemClock.sleep(2100);
            click272("增加进度","com.android.chrome");
            find272("已完成 50%","com.android.chrome",3000);
            log.append("\nPASS Chrome content opened and clicked");
        }finally{
            android.view.accessibility.AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();
            if(root!=null&&"com.android.chrome".equals(String.valueOf(root.getPackageName())))sendKeyDownUpSync(4);
        }
        SystemClock.sleep(850);
        for(int i=0;i<12&&!w.hasWindowFocus();i++)SystemClock.sleep(180);
        if(!w.hasWindowFocus())throw new AssertionError("focus after Chrome");
        check("original code after Chrome","$('.snippet [data-web=run]')&&!livePreview",2200);
    }
    void previews271(MainActivity a)throws Exception{
        testData271();
        Picker picker=new Picker(a);
        JSONObject txt=picker.pack("测试.txt","text/plain","测试内容".getBytes("UTF-8"));
        android.graphics.Bitmap sample=android.graphics.Bitmap.createBitmap(32,32,android.graphics.Bitmap.Config.ARGB_8888);
        sample.eraseColor(android.graphics.Color.CYAN);
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        sample.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,bytes);sample.recycle();
        JSONObject jpg=picker.pack("测试.jpg","image/jpeg",bytes.toByteArray());
        js("current().files=["+txt+","+jpg+"];syncSelection();preview()");
        SystemClock.sleep(450);tapControl("#sheet [data-a='peek:0']");
        check("attachment text","$('#sheet pre')?.textContent==='测试内容'",2500);
        tapControl("#sheet [data-a=preview]");SystemClock.sleep(360);
        tapControl("#sheet [data-a='peek:1']");
        check("attachment JPEG","$('#sheet img')?.naturalWidth===32",2500);
        js("closePanel();current().files=[];syncSelection();toEnd()");
        SystemClock.sleep(380);
        check("horizontal by default","$('.snippet pre').scrollWidth>$('.snippet pre').clientWidth&&$('.snippet [data-code=wrap]').ariaPressed==='false'",2400);
        SystemClock.sleep(320);
        int y=Integer.parseInt(js("Math.round(($('.snippet pre').getBoundingClientRect().top+12)*devicePixelRatio)"));
        long t=SystemClock.uptimeMillis();
        touch(t,0,750,y);
        for(int k=1;k<=20;k++){SystemClock.sleep(21);touch(t,2,750-k*24,y);}
        touch(t,1,270,y);
        check("horizontal swipe stays in code","$('.snippet pre').scrollLeft>20&&!body.classList.contains('drawer')",2600);
        SystemClock.sleep(650);
        js("window.prevX=$('.snippet pre').scrollLeft;go(null);go(42)");
        check("code scroll restored","Math.abs(prevX-$('.snippet pre').scrollLeft)<2",1500);
        js("current().messages[0].a='很长的消息'.repeat(900);paint(current())");
        check("long disclosure","$('details.long')&&!$('details.long').open",1700);
        tapControl("details.long summary");
        check("long text expanded","$('details.long').open",1500);
    }
    void gif271(MainActivity a)throws Exception{
        testData271();
        js("constGIF271()");
        check("GIF file rendered","$('#imageResult img')?.naturalWidth===1",4000);
        SystemClock.sleep(400);tapControl("#imageResult img");
        check("GIF zoom","$('#photoStage img')?.naturalWidth===1",2500);
        SystemClock.sleep(700);
        int[] pos=new int[2];runOnMainSync(()->w.getLocationOnScreen(pos));
        int y=Integer.parseInt(js("Math.round(($('#photoStage').getBoundingClientRect().top+$('#photoStage').offsetHeight/2)*devicePixelRatio)"));
        boolean red=false,green=false;
        for(int i=0;i<18&&!(red&&green);i++){
            if(!w.hasWindowFocus())throw new AssertionError("lost focus");
            android.graphics.Bitmap bm=getUiAutomation().takeScreenshot();
            int px=bm.getPixel(pos[0]+w.getWidth()/2,pos[1]+y);bm.recycle();
            red|=android.graphics.Color.red(px)>200&&android.graphics.Color.green(px)<40;
            green|=android.graphics.Color.green(px)>200&&android.graphics.Color.red(px)<40;
            SystemClock.sleep(73);
        }
        if(!red||!green)throw new AssertionError("missing frames "+red+" "+green);
        log.append("\nPASS animated GIF two live frames");
    }
    void split271(MainActivity a)throws Exception{
        testData271();
        int full=w.getHeight();
        runOnMainSync(()->a.startActivity(new Intent(a,SplitPeer.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT|Intent.FLAG_ACTIVITY_MULTIPLE_TASK)));
        for(int i=0;i<120&&!a.isInMultiWindowMode();i++)SystemClock.sleep(250);
        if(!a.isInMultiWindowMode())throw new AssertionError("no split");
        SystemClock.sleep(1300);
        log.append("\nPASS system multiwindow "+js("[innerWidth,innerHeight]"));
        boolean lower=part.equals("lower271");
        int[] before=new int[2];runOnMainSync(()->w.getLocationOnScreen(before));
        boolean bottom=before[1]>a.getWindowManager().getMaximumWindowMetrics().getBounds().height()/3;
        if(lower!=bottom&&a.isInMultiWindowMode()&&SplitPeer.visible){
            android.graphics.Rect screen=a.getWindowManager().getMaximumWindowMetrics().getBounds();
            for(int n=0;n<2;n++){
                long start=SystemClock.uptimeMillis();
                for(int action:new int[]{0,1}){
                    MotionEvent ev=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,screen.width()/2,screen.height()/2,0);
                    ev.setSource(InputDevice.SOURCE_TOUCHSCREEN);getUiAutomation().injectInputEvent(ev,true);ev.recycle();
                    SystemClock.sleep(56);
                }
            }
            SystemClock.sleep(1300);
            int[] origin=new int[2];runOnMainSync(()->w.getLocationOnScreen(origin));
            if((origin[1]>screen.height()/3)!=lower)throw new AssertionError("wrong pane");
            log.append("\nPASS swapped panes");
        }
        if(!w.hasWindowFocus()){
            int[] xy=new int[2];runOnMainSync(()->w.getLocationOnScreen(xy));
            if(!a.isInMultiWindowMode()||!SplitPeer.visible)throw new AssertionError("unrelated task");
            long t=SystemClock.uptimeMillis();
            for(int action:new int[]{0,1}){
                MotionEvent ev=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,xy[0]+40,xy[1]+w.getHeight()/2,0);
                ev.setSource(InputDevice.SOURCE_TOUCHSCREEN);getUiAutomation().injectInputEvent(ev,true);ev.recycle();
            }
            SystemClock.sleep(650);
        }
        log.append(lower?"\nPASS bottom split":"\nPASS top split");
        if(!w.hasWindowFocus()||!SplitPeer.visible)throw new AssertionError("split focus");
        js("document.querySelector('.turn details').open=false;toEnd()");
        capturePanel(lower?320:310);
        tapControl("#threadMore");
        check("split more","body.classList.contains('modal')&&sheet.scrollWidth<=sheet.clientWidth+1",1800);
        SystemClock.sleep(450);capturePanel(lower?321:311);
        sendKeyDownUpSync(4);SystemClock.sleep(430);
        tapControl("#input");
        check("split keyboard focus","document.activeElement===input&&!body.classList.contains('modal')",3000);
        log.append("\nKeyboard "+js("body.classList.contains('ime')"));
        js("input.value='分屏草稿\\n第二行\\n第三行';input.oninput()");
        SystemClock.sleep(650);capturePanel(lower?322:312);
        log.append("\nIME "+js("[innerHeight,getComputedStyle(body).getPropertyValue('--bot'),$('#stage').offsetHeight,$('#send').getBoundingClientRect().bottom]"));
        check("3 lines visible","input.scrollHeight<=input.clientHeight+1",1500);
        check("composer clear of IME","$('#send').getBoundingClientRect().bottom<=innerHeight-parseFloat(getComputedStyle(body).getPropertyValue('--bot'))+1",1400);
        js("input.blur()");SystemClock.sleep(650);
        if(!a.isInMultiWindowMode()||!SplitPeer.visible)throw new AssertionError("split lost");
        int[] xy=new int[2];runOnMainSync(()->w.getLocationOnScreen(xy));
        android.graphics.Rect screen=a.getWindowManager().getMaximumWindowMetrics().getBounds();
        int x=screen.width()/2,y=screen.height()/2,delta=xy[1]>screen.height()/3?-1:1;
        long t=SystemClock.uptimeMillis();
        for(int i=0;i<=24;i++){
            MotionEvent ev=MotionEvent.obtain(t,SystemClock.uptimeMillis(),i==0?0:i==24?1:2,x,y+delta*i*screen.height()/144,0);
            ev.setSource(InputDevice.SOURCE_TOUCHSCREEN);getUiAutomation().injectInputEvent(ev,true);ev.recycle();SystemClock.sleep(22);
        }
        SystemClock.sleep(1100);
        log.append("\nResized "+js("[innerWidth,innerHeight]"));
        if(w.getHeight()<full*.55)throw new AssertionError("divider not moved");
        if(w.hasWindowFocus()&&SplitPeer.visible)capturePanel(lower?323:313);
        runOnMainSync(SplitPeer::leave);
        SystemClock.sleep(1900);
        check("fullscreen draft restored","input.value.startsWith('分屏草稿')&&innerHeight*devicePixelRatio>"+(full-10),4500);
    }
    void audit271() throws Exception{
        boolean small=part.endsWith("Small");
        if(small)runOnMainSync(()->{
            android.view.ViewGroup.LayoutParams layout=w.getLayoutParams();
            float d=w.getResources().getDisplayMetrics().density;
            layout.width=Math.round(320*d);layout.height=Math.round(540*d);
            w.setLayoutParams(layout);w.getSettings().setTextZoom(125);
        });
        SystemClock.sleep(400);
        String script;
        try(java.io.InputStream f=getTargetContext().getAssets().open("ui271.js")){
            script=new String(f.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        }
        js(script);
        check("audit loaded","window.suite271?.length>0",2000);
        int count=Integer.parseInt(js("suite271.length"));
        log.append("\nViewport "+js("[innerWidth,innerHeight]"));
        for(int i=0;i<count;i++){
            String ref="suite271["+i+"]";
            JSONObject item=new JSONObject(js(ref));
            if(part.startsWith("uxAudit")&&"成果 3".equals(item.optString("name")))continue;
            try{
                String result=js(ref+".run()");
                if(!"true".equals(result))throw new AssertionError(result);
                if(item.has("tap")){
                    SystemClock.sleep(110);
                    String coords=js(ref+".point()");
                    if(!coords.startsWith("["))throw new AssertionError(coords);
                    org.json.JSONArray point=new org.json.JSONArray(coords);
                    int[] pos=new int[2];
                    runOnMainSync(()->w.getLocationOnScreen(pos));
                    if(!w.hasWindowFocus())throw new AssertionError("lost focus");
                    long t=SystemClock.uptimeMillis();
                    for(int action:new int[]{0,1}){
                        MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,
                            pos[0]+point.getInt(0),pos[1]+point.getInt(1),0);
                        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                        try{if(!getUiAutomation().injectInputEvent(e,true))throw new AssertionError("tap failed");}
                        finally{e.recycle();}
                        if(action==0)SystemClock.sleep(item.optBoolean("hold")?710:65);
                    }
                }
                SystemClock.sleep(item.optInt("wait",340));
                String status=js(ref+".verify()");
                if(!"true".equals(status))throw new AssertionError(status);
                log.append("\nPASS "+item.getString("name"));
            }catch(Throwable e){log.append("\nFAIL "+item.getString("name")+" "+e);}
            if(!part.startsWith("uxAudit")&&item.has("shot"))capturePanel(item.getInt("shot")+(small?100:0));
        }
        log.append("\nErrors "+js("errors271"));
        check("no page errors","!errors271.length",500);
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
        MainActivity host=(MainActivity)w.getContext();
        if(!w.hasWindowFocus()&&!sheetFocus(host))throw new AssertionError("test lost foreground");
        android.graphics.Bitmap bitmap=getUiAutomation().takeScreenshot();
        if(bitmap==null||(!w.hasWindowFocus()&&!sheetFocus(host)))throw new AssertionError("no test screenshot");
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

    void camera27(MainActivity a)throws Exception{
        js("go(create().id);choice={owner:current()}");
        java.io.File dir=Outputs.directory(a);dir.mkdirs();
        java.io.File image=new java.io.File(dir,java.util.UUID.randomUUID()+".jpg");
        android.net.Uri uri=new android.net.Uri.Builder().scheme("content").authority(a.getPackageName()+".outputs").appendPath(image.getName()).appendQueryParameter("name","Camera.jpg").build();
        a.getSharedPreferences("camera",0).edit().putString("pending",uri.toString()).commit();
        android.graphics.Bitmap sample=android.graphics.Bitmap.createBitmap(3600,2400,android.graphics.Bitmap.Config.ARGB_8888);
        sample.eraseColor(android.graphics.Color.RED);
        try(java.io.OutputStream stream=a.getContentResolver().openOutputStream(uri)){
           sample.compress(android.graphics.Bitmap.CompressFormat.JPEG,95,stream);
        }
        sample.recycle();
        android.media.ExifInterface info=new android.media.ExifInterface(image);
        info.setAttribute(android.media.ExifInterface.TAG_ORIENTATION,"6");info.saveAttributes();
        runOnMainSync(()->new Picker(a).result(Picker.CAMERA,-1,null));
        check("full camera result without intent","current().files?.[0]?.mime==='image/jpeg'",9000);
        String id=new JSONObject(js("current().files[0]")).getString("id");
        android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();opts.inJustDecodeBounds=true;
        android.graphics.BitmapFactory.decodeFile(Picker.draft(a,id).getPath(),opts);
        if(opts.outWidth!=2400||opts.outHeight!=3600)throw new AssertionError("EXIF dimensions "+opts.outWidth+" "+opts.outHeight);
        log.append("\nPASS full dimensions and rotated EXIF");
        try{a.getContentResolver().openOutputStream(uri).close();throw new AssertionError("stale grant");}
        catch(java.io.FileNotFoundException expected){log.append("\nPASS stale write blocked");}
        js("dispatchAction('dropFile:0');closePanel();go(null)");
    }
    void backup27(MainActivity a)throws Exception{
        String marker="private QA backup 中文";
        JSONObject item=new Picker(a).pack("备份.txt","text/plain",marker.getBytes("UTF-8"));
        js("go(create().id);current().files=["+item+"];input.value='备份草稿';input.oninput();window.countBackup=JSON.parse(PixelBackups.list()).length;preferences();$('#sheet [data-a=maintenance]').click()");
        deskTap("backups");deskTap("save");
        check("encrypted snapshot","JSON.parse(PixelBackups.list()).length===countBackup+1&&$('#backupList .softCard')",8000);
        String name=new org.json.JSONArray(a.backups.list()).getString(0);
        java.io.File file=new java.io.File(new java.io.File(a.getFilesDir(),"backups"),name);
        byte[] archive=java.nio.file.Files.readAllBytes(file.toPath());
        if(new String(archive,"ISO-8859-1").contains("private QA backup"))throw new AssertionError();
        archive[archive.length-1]^=1;
        try{a.backups.restore(new java.io.ByteArrayInputStream(archive));throw new AssertionError("modified archive accepted");}
        catch(java.security.GeneralSecurityException expected){log.append("\nPASS damaged archive rejected");}
        js("closePanel();input.value='另一个草稿';current().files=[];input.oninput()");
        Picker.draft(a,item.getString("id")).delete();
        try(java.io.InputStream in=new java.io.FileInputStream(file)){a.backups.restore(in);}
        log.append("\nDisk state "+a.getSharedPreferences("workspace",0).getString("state","").contains("备份草稿"));
        runOnMainSync(a::reloadWorkspace);
        SystemClock.sleep(2100);
        log.append("\nDraft state "+js("[input.value==='备份草稿',current()?.draft==='备份草稿',current()?.files?.[0]?.name==='备份.txt',!!service,connecting]"));
        check("restored after reload","service&&!connecting&&input.value==='备份草稿'&&current().files[0].name==='备份.txt'",22000);
        if(!marker.equals(new String(java.nio.file.Files.readAllBytes(Picker.draft(a,item.getString("id")).toPath()),"UTF-8")))throw new AssertionError("restored attachment missing");
        log.append("\nPASS restored attachment contents");
        js("go(null)");
    }
    void git27()throws Exception{
        if(!cwd.endsWith("/qa-repo27"))throw new AssertionError();
        js("window.gp={cwd:"+JSONObject.quote(cwd)+",name:'QA Git'};gitDesk(gp)");
        check("git status","$('.gitRow input')",8000);
        deskTap("0");
        check("git patch","$('.desk .ins')",5000);
        js("$('.gitRow input').click();$('#commitMessage').value='验收版本'");
        deskTap("commit");
        check("local commit","$('#sheet').textContent.includes('验收版本')&&!$('.gitRow')",10000);
        deskTap("checkpoint");
        check("checkpoint","$('#sheet').textContent.split('验收版本').length>=3",8000);
        deskTap("branch");js("$('#branchName').value='test/mobile'");deskTap("ok");
        check("new branch","$('#sheet h3').textContent.includes('test/mobile')",8000);
        js("closePanel()");
    }
    void recall27()throws Exception{
        js("preferences();$('#sheet [data-a=recall]').click()");
        check("real memory list","$('#records .recallItem')",9000);
        log.append("\nVisible memory count "+js("document.querySelectorAll('.recallItem').length"));
        js("$('#records button').click()");
        check("real entry readable","$('#sheet pre').textContent.length>0",3000);
        js("closePanel();window.realCall=rpc;window.sample={id:'fake',title:'测试标题',group:'测试分类',body:'测试标题',date:'2026'};rpc=async(op,d)=>{if(op!=='memories')return realCall(op,d);if(d.action==='list')return [sample];if(d.action==='read')return sample;window.lastChange=d;return {submitted:true}};memories(proj())");
        check("fake item","$('#records button')?.textContent.includes('测试标题')",3000);
        js("$('#memorySearch').value='无匹配';$('#memorySearch').oninput()");
        check("no matches","!$('#records button')",2000);
        js("$('#memorySearch').value='测试';$('#memorySearch').oninput();$('#records button').click()");
        deskTap("edit");js("$('#correction').value='已更正'");
        deskTap("confirm");
        check("review edit","lastChange.action==='edit'&&lastChange.text==='已更正'&&lastChange.confirmed",2000);
        js("$('#records button').click()");deskTap("forget");deskTap("cancel");
        check("cancel forget","lastChange.action==='edit'",1000);
        deskTap("forget");deskTap("confirm");
        check("review forget","lastChange.action==='forget'&&lastChange.id==='fake'",2000);
        js("rpc=realCall;closePanel()");
    }
    void timer27()throws Exception{
        if(!cwd.endsWith("/pixel-codex-qa-200"))throw new AssertionError();
        js("state.projects=state.projects.slice(0,2);window.tp={name:'QA',cwd:"+JSONObject.quote(cwd)+",chats:[]};state.pid=state.projects.push(tp)-1;go(null);timedDesk(tp)");
        deskTap("create");
        js("$('#jobText').value='定时只读验收。不要使用工具，只回复 TIMER_OK_27';let d=new Date(Date.now()+20000);$('#runAt').step=1;$('#runAt').value=new Date(+d-d.getTimezoneOffset()*60000).toISOString().slice(0,19)");
        deskTap("create");
        check("saved timer","$('#sheet').textContent.includes('TIMER_OK_27')",3500);
        js("closePanel();location.reload()");
        SystemClock.sleep(1200);
        check("timer survived reload","window.timedDesk&&service&&!connecting&&proj().name==='QA'",15000);
        js("window.pollTimer=async()=>{let r=(await rpc('schedule',{action:'list',cwd:proj().cwd})).find(t=>t.text.includes('TIMER_OK_27'));window.status27=r?.issue||r?.last?.status;if(status27==='completed'){window.testTimer=r;return}setTimeout(pollTimer,1500)};pollTimer()");
        check("real scheduled completion","window.testTimer?.last?.status==='completed'",85000);
        js("timedDesk(proj())");deskTap("result0");
        check("scheduled output","current()?.messages.some(m=>m.a.includes('TIMER_OK_27'))",15000);
        js("timedDesk(proj())");deskTap("remove0");deskTap("confirm");
        check("scheduled entry removed","!$('#sheet').textContent.includes('TIMER_OK_27')",3000);
        js("closePanel();state.projects=state.projects.slice(0,2);state.pid=0;go(null)");
    }
    void verifyGraph()throws Exception{
        WebView primary=w;
        if(Viewer.inspect==null)throw new AssertionError("no viewer");
        w=Viewer.inspect;
        try{
            log.append("\nDiagram "+js("[typeof mermaid,typeof draw,document.body.innerText.slice(0,40),document.querySelectorAll('#chart svg').length]"));
            check("rendered SVG","document.querySelector('#chart svg')",6000);
        }finally{w=primary;}
    }
    void media27()throws Exception{
        js("PixelDevice.diagram('flowchart LR\\nA-->B')");
        SystemClock.sleep(2700);verifyGraph();sendKeyDownUpSync(4);SystemClock.sleep(600);
        android.graphics.pdf.PdfDocument pdf=new android.graphics.pdf.PdfDocument();
        for(int i=0;i<2;i++){
            android.graphics.pdf.PdfDocument.Page page=pdf.startPage(new android.graphics.pdf.PdfDocument.PageInfo.Builder(240,320,i+1).create());
            page.getCanvas().drawText("QA page "+i,10,40,new android.graphics.Paint());pdf.finishPage(page);
        }
        java.io.File file=new java.io.File(getTargetContext().getCacheDir(),"qa.pdf");
        try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){pdf.writeTo(out);}
        pdf.close();
        MainActivity a=(MainActivity)w.getContext();
        runOnMainSync(()->Viewer.pdf(a,file,"QA"));
        SystemClock.sleep(1600);
        WebView primary=w;w=Viewer.inspect;
        runOnMainSync(()->w.getSettings().setJavaScriptEnabled(true));
        check("PDF decoded","document.images[0]?.naturalWidth>100",5000);
        w=primary;capturePanel(299);
        tapNative(a,"下一页");
        SystemClock.sleep(650);
        if(getUiAutomation().getRootInActiveWindow().findAccessibilityNodeInfosByText("2 / 2").isEmpty())throw new AssertionError("page 2");
        log.append("\nPASS second PDF page");
        tapNative(a,"上一页");
        SystemClock.sleep(650);sendKeyDownUpSync(4);SystemClock.sleep(500);
        js("zoomImage('data:image/gif;base64,R0lGODlhAQABAAD/ACwAAAAAAQABAAACADs=','q.png',{outputs:[{path:'q.png'}]})");
        check("photo preview","$('#photoStage img')?.naturalWidth===1",2000);
        js("closePanel()");
    }
    void deskTap(String action)throws Exception{
        String sel="#sheet [data-do='"+action+"']";
        check("ready "+action,"$("+JSONObject.quote(sel)+")",6000);
        js("$("+JSONObject.quote(sel)+").scrollIntoView({block:'center'})");
        SystemClock.sleep(450);tapVisibleButton(sel);SystemClock.sleep(300);
    }
    void desk27()throws Exception{
        if(!cwd.endsWith("/pixel-codex-qa-200"))throw new AssertionError();
        js("state.projects=state.projects.slice(0,2);window.dp={name:'QA',cwd:"+JSONObject.quote(cwd)+",chats:[]};state.pid=state.projects.push(dp)-1;go(create().id);input.value='原草稿';input.oninput();projectOptions(dp)");
        deskTap("files");deskTap("create");
        js("window.unique='草稿 '+Date.now()+'.md';$('#targetPath').value=unique");
        deskTap("save");
        check("editor","$('.sourceEditor')",6000);
        js("$('.sourceEditor').value='# 验收正文\\n\\n内容'");
        deskTap("diff");
        check("green diff","$('#review .ins')&&$('#review').textContent.includes('验收正文')",4000);
        deskTap("preview");
        check("markdown preview","$('#review h1')",4000);
        deskTap("save");deskTap("attach");
        check("append file keeps draft","input.value.startsWith('原草稿')&&input.value.includes(unique)",1500);
        js("projectOptions(dp)");deskTap("context");
        check("Codex memory status","$('#memoryStatus').textContent.includes('已整合')",5000);
        js("closePanel();go(create().id)");
        js("window.dc=current();dc.messages=[{id:'1',status:'completed',a:'~~~js\\nlet v=1\\n~~~\\n~~~mermaid\\nflowchart LR\\nA-->B\\n~~~'}];render(false)");
        check("fence graph actions","$('.snippet [data-code=graph]')",2000);
        js("$('.snippet [data-code=fold]').click()");
        check("collapsed","$('.snippet pre').hidden",1000);
        js("$('.snippet [data-code=fold]').click();$('.snippet [data-code=graph]').click()");
        SystemClock.sleep(3000);
        verifyGraph();
        sendKeyDownUpSync(4);SystemClock.sleep(500);
        js("dc.messages=[];state.projects=state.projects.slice(0,2);state.pid=0;go(null)");
    }
    void long27() throws Exception {
        js("go(create().id);window.lc=current();lc.messages=Array.from({length:350},(_,i)=>({id:'turn'+i,q:'第'+i+'条消息',a:'回答 '+i+'\\n\\n'+('长文本滚动 '.repeat(16)),status:'completed',steps:['测试']}));lc.running=true;lc.messages.at(-1).status='inProgress';render(false);window.first=flow.querySelector('.turn');first.querySelector('details').open=true");
        check("350 turns","flow.querySelectorAll('.turn').length===350",6000);
        swipe(650,1620);
        SystemClock.sleep(1400);
        js("sc.scrollTop=Math.round(sc.scrollHeight*.44);window.oldTop=sc.scrollTop");
        SystemClock.sleep(300);
        js("window.t0=performance.now();for(let n=0;n<30;n++){lc.messages.at(-1).a+=' 测试';paint(lc)};window.elapsed=performance.now()-t0");
        log.append("\nScroll state "+js("[first===flow.querySelector('.turn'),first.querySelector('details').open,sc.scrollTop,oldTop,flow.lastElementChild.className,flow.lastElementChild.dataset.index,lc.running,elapsed]"));
        check("stable nodes and reading position","first===flow.querySelector('.turn')&&first.querySelector('details').open&&Math.abs(sc.scrollTop-oldTop)<3&&flow.lastElementChild.textContent.includes('测试')",4000);
        log.append("\n30 paints ms "+js("Math.round(elapsed)"));
        js("lc.running=false;input.value='一段中文草稿😄';input.oninput();go(create().id);go(lc.id)");
        log.append("\nAfter switch "+js("[oldTop,sc.scrollTop,input.value==='一段中文草稿😄',flow.querySelector('details').open]"));
        check("switch back to same paragraph","flow.querySelector('details').open&&Math.abs(sc.scrollTop-oldTop)<4&&input.value==='一段中文草稿😄'",3500);
        js("lc.messages=[];go(null)");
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
