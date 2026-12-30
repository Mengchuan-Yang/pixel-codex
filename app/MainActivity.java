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
    WebView page;
    HtmlPreview html;
    AppSheet sheet;
    boolean darkMode=true;
    int[] colors={0xff222222,0xff303030,0xffffffff,0xffc9c9c9,0xff00a6ed,0xffffffff,38};
    private Link link;
    private Picker picker;
    Backups backups;
    private MessageTools messages;
    private ConversationWriter conversation;
    private RootRequest rootRequest;
    private boolean foreground;
    void js(String script) {
        runOnUiThread(()->{
            if (!isDestroyed() && !isFinishing()) page.evaluateJavascript(script,null);
        });
    }
    @Override protected void onPause(){
        foreground=false;
        super.onPause();
    }
    @Override protected void onDestroy(){
        if(sheet!=null)sheet.dismiss();
        rootRequest.close();
        link.close();
        conversation.close();
        messages.close();
        html.destroy();
        page.destroy();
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
    void reloadWorkspace(){page.loadUrl(HOME);}
    private String insetScript="";
    private void applyMode(){
        boolean night=getResources().getConfiguration().isNightModeActive();
        page.evaluateJavascript("window.systemMode && systemMode("+night+")",null);
    }
    @Override public void onConfigurationChanged(Configuration config){
        super.onConfigurationChanged(config);
        applyMode();
        page.requestApplyInsets();
    }
    @Override protected void onResume(){
        super.onResume();
        foreground=true;
        js("window.reconnect && reconnect()");
        applyMode();
    }
    public class Feedback {
        // WebView localStorage may still be buffered when Android reclaims the process.
        @JavascriptInterface public String readState(){
            backups.waitForRead=false;
            return getSharedPreferences("workspace",MODE_PRIVATE).getString("state",null);
        }
        @JavascriptInterface public boolean saveState(String snapshot){
            if(backups.waitForRead)return false;
            return getSharedPreferences("workspace",MODE_PRIVATE).edit().putString("state",snapshot).commit();
        }
        @JavascriptInterface public void timedNotifications(){TimedNotices.register(MainActivity.this);}
        @JavascriptInterface public void diagram(String source){page.post(()->Viewer.diagram(MainActivity.this,source));}
        @JavascriptInterface public void pick(String kind){page.post(()->picker.open(kind));}
        @JavascriptInterface public void rootInfo(){
            page.post(()->{
                if (foreground && hasWindowFocus() && HOME.equals(page.getUrl())) rootRequest.show();
            });
        }
        @JavascriptInterface public void termux(){
            page.post(()->{
                Intent i=getPackageManager().getLaunchIntentForPackage("com.termux");
                if (i!=null) startActivity(i);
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
        @JavascriptInterface public void tick(){
            page.post(()->page.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK));
        }
        @JavascriptInterface public void palette(boolean dark,int paper,int soft,int ink,int muted,int blue,int on,int radius){
            page.post(()->{
                darkMode=dark;
                colors=new int[]{paper,soft,ink,muted,blue,on,Math.max(0,Math.min(48,radius))};
                if(sheet!=null)sheet.refresh();
            });
        }
        @JavascriptInterface public void dark(boolean enabled){
            page.post(()->((View)page.getParent()).setBackgroundColor(enabled?0xff000000:0xfffafafa));
            page.post(()->{
                int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                getWindow().getInsetsController().setSystemBarsAppearance(enabled?0:mask,mask);
            });
        }
    }
    // Physical/keyboard Back can take the legacy path in multi-window mode.
    @Override public void onBackPressed(){backFromPage();}
    private void backFromPage(){
        page.evaluateJavascript("window.navigateBack && navigateBack()",v->{
            if("false".equals(v))moveTaskToBack(true);
        });
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        handle(getIntent());
        getWindow().setDecorFitsSystemWindows(false);
        page=new WebView(this);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
        frame.setOnApplyWindowInsetsListener((view,i)->{
            Insets p=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            float d=getResources().getDisplayMetrics().density;
            view.setPadding(p.left,0,p.right,0);
            insetScript="window.insets && insets("+p.top/d+","+p.bottom/d+","+i.isVisible(WindowInsets.Type.ime())+")";
            page.evaluateJavascript(insetScript,null);
            return WindowInsets.CONSUMED;
        });
        frame.addView(page);
        setContentView(frame);
        page.setBackgroundColor(0xff000000);
        page.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s=page.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowContentAccess(false);
        s.setAllowFileAccess(false);
        s.setBlockNetworkLoads(true);
        link=new Link(this);
        backups=new Backups(this);
        html=new HtmlPreview(this,frame);
        page.addJavascriptInterface(html,"PixelHTML");
        page.addJavascriptInterface(backups,"PixelBackups");
        picker=new Picker(this);
        conversation=new ConversationWriter(this);
        page.addJavascriptInterface(conversation,"Conversation");
        messages=new MessageTools(this);
        page.addJavascriptInterface(messages,"Messages");
        rootRequest=new RootRequest(this);
        page.addJavascriptInterface(link,"PixelLink");
        page.addJavascriptInterface(new Feedback(),"PixelDevice");
        page.setWebViewClient(new WebViewClient(){
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap icon){conversation.reset();html.destroy();}
            @Override public void onPageFinished(WebView w,String url){w.evaluateJavascript(insetScript,null);applyMode();js("offerShare()");}
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r){return true;}
        });
        page.loadUrl(HOME);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::backFromPage);
    }
}
