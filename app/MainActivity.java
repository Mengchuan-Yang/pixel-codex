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
    private Link link;
    private Picker picker;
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
        rootRequest.close();
        link.close();
        page.destroy();
        super.onDestroy();
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if (code>=Picker.VOICE && code<=Picker.FILE) picker.result(code,result,data);
    }
    private void notifyResult(boolean approval){
        if (foreground || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) return;
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("tasks","任务进度",NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
        manager.notify(101,new Notification.Builder(this,"tasks").setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("Pixel Codex").setContentText(approval?"有操作等待确认":"任务已结束，点按查看")
            .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());
    }
    private static final String HOME="file:///android_asset/index.html";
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
            return getSharedPreferences("workspace",MODE_PRIVATE).getString("state",null);
        }
        @JavascriptInterface public boolean saveState(String snapshot){
            return getSharedPreferences("workspace",MODE_PRIVATE).edit().putString("state",snapshot).commit();
        }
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
        @JavascriptInterface public void notifyTask(boolean approval){page.post(()->notifyResult(approval));}
        @JavascriptInterface public boolean night(){return getResources().getConfiguration().isNightModeActive();}
        @JavascriptInterface public void tick(){
            page.post(()->page.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK));
        }
        @JavascriptInterface public void dark(boolean enabled){
            page.post(()->((View)page.getParent()).setBackgroundColor(enabled?0xff000000:0xfffafafa));
            page.post(()->{
                int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                getWindow().getInsetsController().setSystemBarsAppearance(enabled?0:mask,mask);
            });
        }
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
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
        picker=new Picker(this);
        rootRequest=new RootRequest(this);
        page.addJavascriptInterface(link,"PixelLink");
        page.addJavascriptInterface(new Feedback(),"PixelDevice");
        page.setWebViewClient(new WebViewClient(){
            @Override public void onPageFinished(WebView w,String url){w.evaluateJavascript(insetScript,null);applyMode();}
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r){return true;}
        });
        page.loadUrl(HOME);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,()->page.evaluateJavascript("window.navigateBack && navigateBack()",v->{
            if(!"true".equals(v)) moveTaskToBack(true);
        }));
    }
}
