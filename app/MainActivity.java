package local.pixelagent.codex;
import android.app.*;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.Manifest;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.graphics.Insets;
public class MainActivity extends Activity {
    volatile WebView page;
    private volatile boolean rendererLost;
    private long lastLoss;
    private int recentLosses;
    private android.widget.FrameLayout frame;
    boolean hasPage(){return !rendererLost&&!isDestroyed()&&!isFinishing();}
    HtmlPreview html;
    AppSheet sheet;
    final PanelMotion panelMotion=new PanelMotion(this);
    final SheetLens sheetLens=new SheetLens(this);
    boolean darkMode=true;
    boolean liquid;
    int[] colors={0xff222222,0xff303030,0xffffffff,0xffc9c9c9,0xff00a6ed,0xffffffff,38};
    private Link link;
    private Shutdown shutdown;
    private long lastTap;
    boolean visibleForExit(AppSheet dialog){
        return foreground&&hasPage()&&HOME.equals(page.getUrl())&&
            (dialog==null?hasWindowFocus():dialog.isShowing()&&dialog.getWindow().getDecorView().hasWindowFocus());
    }
    // Replies travel as data. Only the bundled, network-disabled top page
    // gets a channel. No actions or requests are accepted on this port.
    private WebMessagePort replyPort;
    private volatile String replyPrefix;
    private void closeReplies(){
        replyPrefix=null;
        WebMessagePort old=replyPort;
        replyPort=null;
        if(old!=null)try{old.close();}catch(RuntimeException ignored){}
    }
    private void openReplies(WebView w){
        if(replyPort!=null||!HOME.equals(w.getUrl()))return;
        try{
            WebMessagePort[] ports=w.createWebMessageChannel();
            replyPort=ports[0];
            replyPort.setWebMessageCallback(new WebMessagePort.WebMessageCallback(){
                @Override public void onMessage(WebMessagePort port,WebMessage message){
                    if(port!=replyPort||w!=page||!hasPage()||replyPrefix!=null)return;
                    String key=message.getData();
                    if(key!=null&&key.matches("[0-9a-f]{32}"))replyPrefix=key+"-";
                }
            });
            // file: has an opaque origin. Transfer just the empty endpoint.
            w.postWebMessage(new WebMessage("workspace-replies",new WebMessagePort[]{ports[1]}),android.net.Uri.EMPTY);
        }catch(RuntimeException unsupported){closeReplies();}
    }
    boolean repliesReady(){return replyPrefix!=null;}
    private void legacyReply(String id,String line){
        js("receive("+org.json.JSONObject.quote(id)+","+org.json.JSONObject.quote(line)+")");
    }
    // The normal path constructs the payload off the UI thread.
    void reply(String id,String line){
        String prefix=replyPrefix;
        if(prefix==null||!id.startsWith(prefix)){
            legacyReply(id,line);
            return;
        }
        String frameData=id+"\n"+line;
        runOnUiThread(()->{
            if(!hasPage())return;
            if(!prefix.equals(replyPrefix)){
                if(replyPrefix==null)legacyReply(id,line);
                return;
            }
            try{
                replyPort.postMessage(new WebMessage(frameData));
            }catch(RuntimeException unsupported){
                closeReplies();
                legacyReply(id,line);
            }
        });
    }
    private Picker picker;
    Backups backups;
    WorkspaceStore workspace;
    private MessageTools messages;
    private ConversationWriter conversation;
    private RootRequest rootRequest;
    private boolean foreground;
    void js(String script) {
        runOnUiThread(()->{
            if(hasPage())page.evaluateJavascript(script,null);
        });
    }
    // Request fast presentation only during interaction and its settling
    // animation. This doesn't schedule frames or change system display policy.
    private final Runnable settleRate=this::releaseRate;
    private WebView fastView;
    private float priorRate;
    private void releaseRate(){
        if(fastView==null)return;
        fastView.removeCallbacks(settleRate);
        if(android.os.Build.VERSION.SDK_INT>=36&&fastView==page&&!rendererLost)
            fastView.setRequestedFrameRate(priorRate);
        fastView=null;
    }
    private void touchRate(WebView view,int action){
        if(android.os.Build.VERSION.SDK_INT<36||view!=page||!foreground)return;
        if(action==MotionEvent.ACTION_DOWN){
            view.removeCallbacks(settleRate);
            if(fastView!=null)return;
            android.os.PowerManager power=getSystemService(android.os.PowerManager.class);
            if(power.isPowerSaveMode()||power.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_MODERATE){
                releaseRate();
                return;
            }
            priorRate=view.getRequestedFrameRate();
            fastView=view;
            view.setRequestedFrameRate(120f);
        }else if(fastView!=null&&(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP)){
            view.postDelayed(settleRate,550);
        }
    }
    @Override protected void onPause(){
        releaseRate();
        foreground=false;
        if(shutdown!=null)shutdown.cancel();
        super.onPause();
    }
    @Override protected void onDestroy(){
        if(sheet!=null)sheet.dismiss();
        sheetLens.clear();
        panelMotion.destroy();
        rootRequest.close();
        closeReplies();
        link.close();
        conversation.close();
        messages.close();
        html.destroy();
        if(!rendererLost){frame.removeView(page);page.destroy();}
        super.onDestroy();
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if ((code==Backups.IMPORT||code==Backups.EXPORT)&&result==RESULT_OK)backups.result(code,data);
        if (code>=Picker.CAMERA && code<=Picker.GROUP) picker.result(code,result,data);
    }
    private volatile String dispatch="";
    private volatile Intent incoming;
    private void handle(Intent intent){
        if(Intent.ACTION_SEND.equals(intent.getAction())||Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction()))
            incoming=intent;
        String id=intent.getStringExtra("dispatch");
        if(id!=null && ("all".equals(id)||id.matches("[0-9a-f]{32}"))
            && (getPackageName()+".task."+id).equals(intent.getAction())){
            dispatch=id;
            intent.removeExtra("dispatch");
        }
    }
    @Override public void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);handle(intent);
        js("window.openDispatch && openDispatch();window.offerShare && offerShare()");
    }
    private static final String HOME="file:///android_asset/index.html";
    void reloadWorkspace(){if(hasPage())page.loadUrl(HOME);}
    private String insetScript="";
    private String deliveredInsets;
    private void applyMode(){
        if(!hasPage())return;
        boolean night=getResources().getConfiguration().isNightModeActive();
        page.evaluateJavascript("window.systemMode && systemMode("+night+")",null);
    }
    @Override public void onConfigurationChanged(Configuration config){
        super.onConfigurationChanged(config);
        applyMode();
        frame.requestApplyInsets();
    }
    @Override protected void onResume(){
        super.onResume();
        foreground=true;
        if(WorkspaceSession.enabled(this)&&!WorkspaceSession.active()&&!WorkspaceSession.set(this,true))
            js("window.toast && toast('暂时无法启动后台常驻')");
        else if(WorkspaceSession.active())WorkspaceSession.ensure(this);
        js("window.reconnect && reconnect()");
        applyMode();
    }
    public class Feedback {
        // WebView localStorage may still be buffered when Android reclaims the process.
        @JavascriptInterface public String readState(){
            synchronized(workspace){
                backups.waitForRead=false;
                return workspace.read();
            }
        }
        @JavascriptInterface public boolean saveState(String snapshot){
            synchronized(workspace){
                return !backups.waitForRead&&workspace.write(snapshot);
            }
        }
        @JavascriptInterface public boolean saveDraft(String json){
            synchronized(workspace){
                return !backups.waitForRead&&workspace.draft(json);
            }
        }
        @JavascriptInterface public void timedNotifications(){TimedNotices.register(MainActivity.this);}
        @JavascriptInterface public String liveStatus(){return LiveTask.status(MainActivity.this);}
        @JavascriptInterface public void promotionSettings(){
            page.post(()->{if(visibleForExit(null))LiveTask.settings(MainActivity.this);});
        }
        @JavascriptInterface public boolean linkedPower(){return PhonePower.linked(MainActivity.this);}
        @JavascriptInterface public void requestExit(){
            page.post(()->{
                if(!visibleForExit(null)||!PhonePower.linked(MainActivity.this)||lastTap==0||
                   android.os.SystemClock.uptimeMillis()-lastTap>1500){
                    js("window.powerBusy=false;toast('请从更多页点按关机退出')");
                    return;
                }
                lastTap=0;
                if(shutdown==null)shutdown=new Shutdown(MainActivity.this,link);
                shutdown.request();
            });
        }
        @JavascriptInterface public boolean resident(){return WorkspaceSession.enabled(MainActivity.this);}
        @JavascriptInterface public void setResident(boolean on){
            page.post(()->{
                if(!foreground||!hasPage()||!hasWindowFocus()||!HOME.equals(page.getUrl()))return;
                if(!WorkspaceSession.set(MainActivity.this,on)){
                    js("toast('暂时无法启动后台常驻')");
                    return;
                }
                js("window.refreshResident && refreshResident()");
            });
        }
        @JavascriptInterface public void diagram(String source){page.post(()->Viewer.diagram(MainActivity.this,source));}
        @JavascriptInterface public void pick(String kind){page.post(()->picker.open(kind));}
        @JavascriptInterface public void rootInfo(){
            page.post(()->{
                if (foreground && hasWindowFocus() && HOME.equals(page.getUrl())) rootRequest.show();
            });
        }
        @JavascriptInterface public void preparePanel(int id){page.post(()->panelMotion.prepare(id));}
        @JavascriptInterface public void armPanel(int id,float w,float h,boolean side,
                                                   float tl,float tr,float br,float bl,int smooth){
            page.post(()->panelMotion.arm(id,w,h,side,tl,tr,br,bl,smooth));
        }
        @JavascriptInterface public void movePanel(int id,String action){page.post(()->panelMotion.move(id,action));}
        @JavascriptInterface public float panelShift(){return panelMotion.position();}
        @JavascriptInterface public void finishPanel(int id){page.post(()->panelMotion.finish(id));}
        @JavascriptInterface public void termux(){
            page.post(()->{
                if(!foreground||!hasPage()||!hasWindowFocus()||!HOME.equals(page.getUrl()))return;
                Intent i=getPackageManager().getLaunchIntentForPackage("com.termux");
                try{
                    if(i!=null){startActivity(i);return;}
                }catch(android.content.ActivityNotFoundException|SecurityException ignored){}
                js("toast('无法打开 Termux，请检查安装状态')");
            });
        }
        @JavascriptInterface public boolean permission(){
            return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED;
        }
        @JavascriptInterface public void requestNotifications(){
            page.post(()->requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},1));
        }
        @JavascriptInterface public void output(String cwd,String path,String action){
            page.post(()->{if(foreground&&hasWindowFocus())Outputs.open(MainActivity.this,link,cwd,path,action);});
        }
        @JavascriptInterface public boolean incoming(){return incoming!=null;}
        @JavascriptInterface public void accept(boolean take){
            Intent i=incoming;incoming=null;
            if(i!=null)page.post(()->{
                if(getIntent()==i)setIntent(new Intent(Intent.ACTION_MAIN));
            });
            if(take&&i!=null)page.post(()->{
                try{
                    if("text/plain".equals(i.getType())&&!i.hasExtra(Intent.EXTRA_STREAM)&&i.getStringExtra(Intent.EXTRA_TEXT)!=null){
                        String s=i.getStringExtra(Intent.EXTRA_TEXT);
                        if(s.matches("PX-[0-9a-f]{16}")&&s.equals(i.getStringExtra("px"))&&i.getIntExtra("count",0)>0){
                            picker.result(Picker.GROUP,RESULT_OK,i);
                            return;
                        }
                        js("picked({sharedText:"+org.json.JSONObject.quote(s.substring(0,Math.min(s.length(),64000)))+"})");
                    }else picker.group(i);
                }catch(Exception e){js("picked(null,'无法导入分享内容')");}
            });
        }
        @JavascriptInterface public String dispatch(){String value=dispatch;dispatch="";return value;}
        @JavascriptInterface public void watch(String nonce){
            if(!nonce.matches("[0-9a-f]{32}"))return;
            page.post(()->{
                try{startForegroundService(new Intent(MainActivity.this,Monitor.class).putExtra("nonce",nonce));}
                catch(RuntimeException e){js("toast('无法开启后台监控，回到任务中心查看进度')");}
            });
        }
        @JavascriptInterface public boolean night(){return getResources().getConfiguration().isNightModeActive();}
        // Only cursor navigation within this WebView. No shell, global
        // injection or replacement input method is needed.
        @JavascriptInterface public void moveCaret(String direction,boolean select){
            final int code;
            switch(direction){
                case "left":code=KeyEvent.KEYCODE_DPAD_LEFT;break;
                case "right":code=KeyEvent.KEYCODE_DPAD_RIGHT;break;
                case "up":code=KeyEvent.KEYCODE_DPAD_UP;break;
                case "down":code=KeyEvent.KEYCODE_DPAD_DOWN;break;
                case "home":code=KeyEvent.KEYCODE_MOVE_HOME;break;
                case "end":code=KeyEvent.KEYCODE_MOVE_END;break;
                default:return;
            }
            WebView target=page;
            target.post(()->{
                if(!hasPage()||page!=target||!target.hasWindowFocus()||!target.hasFocus()||!HOME.equals(target.getUrl()))return;
                long time=android.os.SystemClock.uptimeMillis();
                int meta=select?KeyEvent.META_SHIFT_ON|KeyEvent.META_SHIFT_LEFT_ON:0;
                KeyEvent key=new KeyEvent(time,time,KeyEvent.ACTION_DOWN,code,0,meta);
                target.dispatchKeyEvent(key);
                target.dispatchKeyEvent(KeyEvent.changeAction(key,KeyEvent.ACTION_UP));
            });
        }
        @JavascriptInterface public void tick(){
            page.post(()->page.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK));
        }
        @JavascriptInterface public void palette(boolean dark,int paper,int soft,int ink,int muted,int blue,int on,int radius,boolean glass){
            page.post(()->{
                darkMode=dark;
                liquid=glass;
                colors=new int[]{paper,soft,ink,muted,blue,on,Math.max(0,Math.min(48,radius))};
                if(sheet!=null)sheet.refresh();
            });
        }
        @JavascriptInterface public void dark(boolean enabled){
            page.post(()->frame.setBackgroundColor(enabled?0xff000000:0xfffafafa));
            page.post(()->{
                int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                getWindow().getInsetsController().setSystemBarsAppearance(enabled?0:mask,mask);
            });
        }
    }
    // Physical/keyboard Back can take the legacy path in multi-window mode.
    @Override public void onBackPressed(){backFromPage();}
    private void backFromPage(){
        if(!hasPage()){moveTaskToBack(true);return;}
        page.evaluateJavascript("window.navigateBack && navigateBack()",v->{
            if("false".equals(v))moveTaskToBack(true);
        });
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        handle(getIntent());
        getWindow().setDecorFitsSystemWindows(false);
        frame=new android.widget.FrameLayout(this);
        frame.setOnApplyWindowInsetsListener((view,i)->{
            Insets p=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            float d=getResources().getDisplayMetrics().density;
            view.setPadding(p.left,0,p.right,0);
            ScreenCorners corners=ScreenCorners.read(this,i,p);
            insetScript="window.insets && insets("+p.top/d+","+p.bottom/d+","+
                i.isVisible(WindowInsets.Type.ime())+","+corners.arguments()+")";
            if(page!=null&&hasPage()&&!insetScript.equals(deliveredInsets)){
                page.evaluateJavascript(insetScript,null);
                deliveredInsets=insetScript;
            }
            return WindowInsets.CONSUMED;
        });
        setContentView(frame);
        link=new Link(this);
        workspace=new WorkspaceStore(this);
        backups=new Backups(this);
        html=new HtmlPreview(this,frame);
        picker=new Picker(this);
        conversation=new ConversationWriter(this);
        messages=new MessageTools(this);
        rootRequest=new RootRequest(this);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::backFromPage);
        attachWorkspace(false);
    }
    private void attachWorkspace(boolean restored){
        if(isDestroyed()||isFinishing()||restored&&!rendererLost)return;
        deliveredInsets=null;
        page=new WebView(this){
            @Override public boolean dispatchTouchEvent(MotionEvent event){
                if(event.getActionMasked()==MotionEvent.ACTION_UP&&
                   (event.getFlags()&(MotionEvent.FLAG_WINDOW_IS_OBSCURED|MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED))==0)
                    lastTap=event.getEventTime();
                touchRate(this,event.getActionMasked());
                panelMotion.touch(event);
                return super.dispatchTouchEvent(event);
            }
        };
        rendererLost=false;
        frame.addView(page,0);
        page.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        page.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s=page.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowContentAccess(false);
        s.setAllowFileAccess(false);
        s.setBlockNetworkLoads(true);
        page.addJavascriptInterface(html,"PixelHTML");
        page.addJavascriptInterface(backups,"PixelBackups");
        page.addJavascriptInterface(conversation,"Conversation");
        page.addJavascriptInterface(messages,"Messages");
        page.addJavascriptInterface(link,"PixelLink");
        page.addJavascriptInterface(new Feedback(),"PixelDevice");
        page.setWebViewClient(new WebViewClient(){
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap icon){
                if(page==w){panelMotion.clear();closeReplies();conversation.reset();html.destroy();}
            }
            private boolean notify=restored;
            @Override public void onPageFinished(WebView w,String url){
                if(page!=w||!hasPage()||!HOME.equals(url))return;
                openReplies(w);
                w.evaluateJavascript(insetScript,null);deliveredInsets=insetScript;
                applyMode();js("offerShare()");
                if(notify){notify=false;js("toast('页面已恢复，请核对草稿和任务状态')");}
            }
            @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail){
                if(page!=view||rendererLost)return true;
                releaseRate();
                panelMotion.clear();
                rendererLost=true;
                closeReplies();
                frame.removeView(view);
                view.destroy();
                // Reuse pairing and native task tracking. A fresh JS page has its
                // own callback IDs and reconciles pending work before accepting sends.
                frame.post(MainActivity.this::recoverWorkspace);
                return true;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r){return true;}
        });
        page.loadUrl(HOME);
        frame.requestApplyInsets();
    }
    private void recoverWorkspace(){
        if(isDestroyed()||isFinishing()||!rendererLost)return;
        conversation.reset();
        html.destroy();
        if(sheet!=null)sheet.dismiss();
        sheetLens.clear();
        long now=android.os.SystemClock.elapsedRealtime();
        recentLosses=(now-lastLoss<=45000?recentLosses:0)+1;
        lastLoss=now;
        if(recentLosses<=2){attachWorkspace(true);return;}
        AppSheet retry=new AppSheet(this,"页面多次中断",null,0);
        retry.setCancelable(false);
        retry.setMessage("已暂停自动重试。重新加载后，请核对已保存的草稿和任务状态。");
        retry.action("重新加载",true,()->{retry.dismiss();recentLosses=0;attachWorkspace(true);});
        retry.show();
    }
}
