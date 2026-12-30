package local.pixelagent.codex;

import android.content.Intent;
import android.graphics.Rect;
import android.net.Uri;
import android.view.View;
import android.webkit.*;
import android.widget.FrameLayout;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Used only by the trusted app page. The embedded renderer has no JS bridges. */
final class HtmlPreview {
    private final MainActivity host;
    private final FrameLayout frame;
    private int active;
    WebView child;

    HtmlPreview(MainActivity host,FrameLayout frame){this.host=host;this.frame=frame;}
    private boolean live(){
        return !host.isDestroyed()&&!host.isFinishing()&&
            "file:///android_asset/index.html".equals(host.page.getUrl());
    }
    private void status(int id,String state){
        if(live()&&id==active)host.js("window.previewStatus && previewStatus("+id+",'"+state+"')");
    }
    void destroy(){
        WebView old=child;child=null;active=0;
        if(old!=null){
            frame.removeView(old);
            old.destroy();
        }
    }
    @JavascriptInterface public void stop(int id){
        host.page.post(()->{if(id==active)destroy();});
    }
    @JavascriptInterface public void position(int id,int x,int y,int width,int height,int top,int bottom){
        host.page.post(()->{
            if(child==null||id!=active)return;
            WebView page=host.page;
            int start=Math.max(0,Math.max(top,y)),end=Math.min(page.getHeight(),Math.min(bottom,y+height));
            if(x<0||width<16||height<16||x+width>page.getWidth()+2||height>page.getHeight()*2||end<=start){
                child.setVisibility(View.INVISIBLE);return;
            }
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)child.getLayoutParams();
            if(lp.width!=width||lp.height!=height||lp.leftMargin!=x||lp.topMargin!=y){
                lp.width=width;lp.height=height;lp.leftMargin=x;lp.topMargin=y;
                child.setLayoutParams(lp);
            }
            child.setClipBounds(new Rect(0,start-y,width,end-y));
            child.setVisibility(View.VISIBLE);
        });
    }
    @JavascriptInterface public void start(int id,String html){
        host.page.post(()->{
            if(!live()||id<=0||html==null||html.length()>2097152)return;
            destroy();active=id;
            WebView w=new WebView(host){
                @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){
                    Rect clip=getClipBounds();
                    if(e.getActionMasked()==android.view.MotionEvent.ACTION_DOWN&&clip!=null&&
                        !clip.contains((int)e.getX(),(int)e.getY()))return false;
                    return super.dispatchTouchEvent(e);
                }
            };
            child=w;
            w.setVisibility(View.INVISIBLE);
            w.setBackgroundColor(host.colors[0]);
            w.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            w.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
            w.setContentDescription("离线 HTML 交互预览");
            WebSettings s=w.getSettings();
            s.setAllowFileAccess(false);s.setAllowContentAccess(false);
            s.setBlockNetworkLoads(true);s.setDomStorageEnabled(false);s.setDatabaseEnabled(false);
            s.setGeolocationEnabled(false);s.setCacheMode(WebSettings.LOAD_NO_CACHE);
            s.setMediaPlaybackRequiresUserGesture(true);
            s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);
            s.setJavaScriptEnabled(true);
            w.setDownloadListener((url,agent,disposition,mime,size)->status(id,"blocked"));
            w.setWebChromeClient(new WebChromeClient(){
                @Override public boolean onConsoleMessage(ConsoleMessage msg){
                    if(msg.messageLevel()==ConsoleMessage.MessageLevel.ERROR)status(id,"error");
                    return true;
                }
                @Override public void onPermissionRequest(PermissionRequest request){request.deny();}
                @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> response,FileChooserParams params){
                    response.onReceiveValue(null);status(id,"blocked");return true;
                }
            });
            w.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
                    if("about:srcdoc".equals(request.getUrl().toString()))return false;
                    status(id,"blocked");return true;
                }
                @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                    return new WebResourceResponse("text/plain","utf-8",new ByteArrayInputStream(new byte[0]));
                }
                @Override public void onPageFinished(WebView view,String url){
                    if(child==view)status(id,"ready");
                }
                @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail error){
                    if(child==view){status(id,"failed");destroy();}
                    return true;
                }
            });
            frame.addView(w,new FrameLayout.LayoutParams(1,1));
            String policy="<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; "+
                "script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data: blob:; "+
                "media-src data: blob:; font-src data:; connect-src 'none'; frame-src 'none'; "+
                "worker-src 'none'; base-uri 'none'; form-action 'none'; object-src 'none'\">";
            String page="<!doctype html><meta charset=utf-8>"+policy+
                "<meta name=viewport content='width=device-width,initial-scale=1'>"+
                "<style>html{color-scheme:"+(host.darkMode?"dark":"light")+"}body{font-family:system-ui,sans-serif}img,video,canvas{max-width:100%}</style>"+html;
            String wrapper="<!doctype html><meta name=viewport content='width=device-width,initial-scale=1'>"+
                "<style>body{margin:0}iframe{border:0;display:block;width:100%;height:100vh}</style>"+
                "<iframe sandbox='allow-scripts' referrerpolicy='no-referrer' title='离线预览' srcdoc=\""+
                page.replace("&","&amp;").replace("\"","&quot;")+"\"></iframe>";
            w.loadDataWithBaseURL(null,wrapper,"text/html","UTF-8",null);
        });
    }
    @JavascriptInterface public void chrome(String source){
        if(source==null||source.length()>2097152)return;
        host.page.post(()->{
            if(!live()||!host.hasWindowFocus())return;
            new Thread(()->{
                try{
                    File dir=Outputs.directory(host);dir.mkdirs();
                    File[] expired=dir.listFiles((d,n)->n.endsWith(".html"));
                    if(expired!=null)for(File f:expired)if(f.lastModified()<System.currentTimeMillis()-86400000L)f.delete();
                    File temp=new File(dir,UUID.randomUUID()+".html");
                    String content=(source.startsWith("\uFEFF")?"":"\uFEFF")+source;
                    try(OutputStream out=new FileOutputStream(temp)){out.write(content.getBytes(StandardCharsets.UTF_8));}
                    Uri uri=new Uri.Builder().scheme("content").authority(host.getPackageName()+".outputs")
                        .appendPath(temp.getName()).appendQueryParameter("name","PixelCodex.html").build();
                    host.runOnUiThread(()->{
                        if(live()&&host.hasWindowFocus())openBrowser(host,uri);
                    });
                }catch(IOException e){host.js("toast('无法生成 HTML 副本，请检查剩余空间')");}
            },"html-copy").start();
        });
    }
    static void openBrowser(MainActivity host,Uri uri){
        Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"text/html")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).setPackage("com.android.chrome");
        try{host.startActivity(i);}
        catch(RuntimeException missing){
            try{host.startActivity(Intent.createChooser(i.setPackage(null),"选择浏览器"));}
            catch(RuntimeException ex){host.js("toast('没有可接收 HTML 文件的浏览器')");}
        }
    }
}
