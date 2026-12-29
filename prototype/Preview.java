package local.pixelagent.codexpreview;
import android.app.Activity;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.graphics.Insets;
public class Preview extends Activity {
    private WebView page;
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
        applyMode();
    }
    public class Feedback {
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
        page.addJavascriptInterface(new Feedback(),"PreviewDevice");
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
