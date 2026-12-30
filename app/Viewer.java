package local.pixelagent.codex;
import android.app.*;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Separate, offline view. No native interfaces are exposed to documents. */
final class Viewer {
    static WebView surface(MainActivity a){
        WebView w=new WebView(a);
        WebSettings s=w.getSettings();
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);
        s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
        w.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
        });
        return w;
    }
    static void diagram(MainActivity a,String source){
        if(source.length()>16000){a.js("toast('图表内容太长')");return;}
        WebView w=surface(a);
        w.getSettings().setJavaScriptEnabled(true);
        w.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
            public void onPageFinished(WebView view,String url){
                if(url.equals("file:///android_asset/diagram.html"))
                    w.evaluateJavascript("draw("+JSONObject.quote(source)+")",null);
            }
        });
        AlertDialog d=new AlertDialog.Builder(a).setTitle("Mermaid").setView(w).setPositiveButton("关闭",null).create();
        d.setOnDismissListener(e->w.destroy());d.show();
        w.loadUrl("file:///android_asset/diagram.html");
    }
    static void pdf(MainActivity a,File f,String name){
        ExecutorService worker=Executors.newSingleThreadExecutor();
        WebView w=surface(a);
        AlertDialog d=new AlertDialog.Builder(a).setTitle(name).setView(w)
            .setNegativeButton("上一页",null).setNeutralButton("下一页",null).setPositiveButton("关闭",null).create();
        d.setOnDismissListener(e->{worker.shutdownNow();w.destroy();});d.show();
        class Reader {
            int page=0;
            void show(int index){
                d.getButton(-2).setEnabled(false);d.getButton(-3).setEnabled(false);
                worker.execute(()->{
                    try(PdfRenderer pdf=new PdfRenderer(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY));
                        PdfRenderer.Page p=pdf.openPage(index)){
                        int count=pdf.getPageCount();
                        float scale=2000f/Math.max(p.getWidth(),p.getHeight());
                        Bitmap b=Bitmap.createBitmap(Math.max(1,(int)(p.getWidth()*scale)),Math.max(1,(int)(p.getHeight()*scale)),Bitmap.Config.ARGB_8888);
                        b.eraseColor(Color.WHITE);p.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
                        b.compress(Bitmap.CompressFormat.JPEG,93,buffer);b.recycle();
                        String data=android.util.Base64.encodeToString(buffer.toByteArray(),android.util.Base64.NO_WRAP);
                        a.runOnUiThread(()->{
                            if(!d.isShowing())return;
                            page=index;d.setTitle((page+1)+" / "+count+" · "+name);
                            d.getButton(-2).setEnabled(page>0);d.getButton(-3).setEnabled(page+1<count);
                            w.loadDataWithBaseURL(null,"<meta name=viewport content='width=device-width'><img width='100%' src='data:image/jpeg;base64,"+data+"'>","text/html","UTF-8",null);
                        });
                    }catch(Exception e){a.runOnUiThread(()->{d.dismiss();a.js("toast('无法预览此 PDF，请用其他应用打开')");});}
                });
            }
        }
        Reader r=new Reader();
        d.getButton(-2).setOnClickListener(v->r.show(r.page-1));
        d.getButton(-3).setOnClickListener(v->r.show(r.page+1));r.show(0);
    }
}
