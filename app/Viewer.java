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
    private static class DocumentClient extends WebViewClient {
        private final MainActivity host;
        DocumentClient(MainActivity host){this.host=host;}
        @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
        @Override public boolean onRenderProcessGone(WebView w,RenderProcessGoneDetail error){
            AppSheet sheet=host.sheet;
            if(sheet!=null&&sheet.owns(w)){
                sheet.dismiss();
                host.js("toast('预览页面已关闭，可重新打开文件')");
            }
            return true;
        }
    }
    static WebView surface(MainActivity a){
        WebView w=new WebView(a);
        w.setBackgroundColor(Color.TRANSPARENT);
        WebSettings s=w.getSettings();
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);
        s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);
        w.setWebViewClient(new DocumentClient(a));
        return w;
    }
    static void diagram(MainActivity a,String source){
        if(source.length()>16000){a.js("toast('图表内容太长')");return;}
        WebView w=surface(a);
        w.getSettings().setJavaScriptEnabled(true);
        AppSheet d=new AppSheet(a,"Mermaid 图表",w,84);
        d.action("关闭",false,d::dismiss);
        d.onClose=w::destroy;
        Runnable render=()->{
            int[] colors=a.colors;
            String palette=String.format(java.util.Locale.ROOT,"['#%06x','#%06x','#%06x','#%06x','#%06x']",
                colors[0]&0xffffff,colors[1]&0xffffff,colors[2]&0xffffff,colors[3]&0xffffff,colors[4]&0xffffff);
            w.evaluateJavascript("draw("+JSONObject.quote(source)+","+a.darkMode+","+palette+")",null);
        };
        w.setWebViewClient(new DocumentClient(a){
            public void onPageFinished(WebView view,String url){
                if(d.isShowing()&&url.equals("file:///android_asset/diagram.html")){
                    d.onTheme=render;render.run();
                }
            }
        });
        d.show();
        w.loadUrl("file:///android_asset/diagram.html");
    }
    static void image(MainActivity a,File file,String name){
        WebView w=surface(a);
        AppSheet sheet=new AppSheet(a,name,w,88);
        sheet.action("关闭",false,sheet::dismiss);
        sheet.onClose=w::destroy;sheet.show();
        new Thread(()->{
            try{
                Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(file),(decoder,info,src)->{
                    int longest=Math.max(info.getSize().getHeight(),info.getSize().getWidth());
                    decoder.setTargetSampleSize(Math.max(1,(int)Math.ceil(longest/2560.0)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                try{b.compress(Bitmap.CompressFormat.JPEG,92,out);}finally{b.recycle();}
                String base64=android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);
                a.runOnUiThread(()->{
                    if(!sheet.isShowing())return;
                    w.loadDataWithBaseURL(null,"<meta name=viewport content='width=device-width,maximum-scale=6'>"+
                        "<style>body{margin:0;display:grid;place-items:center;height:100vh}img{max-width:100%;max-height:100vh}</style>"+
                        "<img alt='大图预览' src='data:image/jpeg;base64,"+base64+"'>","text/html","UTF-8",null);
                });
            }catch(Exception e){
                a.runOnUiThread(()->{
                    if(!sheet.isShowing())return;
                    sheet.dismiss();a.js("toast('无法解码图片，请查看文件路径或用其他应用打开')");
                });
            }
        },"image-preview").start();
    }
    static void pdf(MainActivity a,File f,String name){
        ExecutorService worker=Executors.newSingleThreadExecutor();
        WebView w=surface(a);
        AppSheet d=new AppSheet(a,name,w,94);
        Button previous=d.action("上一页",false,()->{}),next=d.action("下一页",false,()->{});
        d.action("关闭",false,d::dismiss);
        d.onClose=()->{worker.shutdownNow();w.destroy();};d.show();
        class Reader {
            int page=0;
            void show(int index){
                previous.setEnabled(false);next.setEnabled(false);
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
                            page=index;d.heading((page+1)+" / "+count+" · "+name);
                            previous.setEnabled(page>0);next.setEnabled(page+1<count);
                            w.loadDataWithBaseURL(null,"<meta name=viewport content='width=device-width'><style>body{margin:0;background:transparent}</style><img width='100%' src='data:image/jpeg;base64,"+data+"'>","text/html","UTF-8",null);
                        });
                    }catch(Exception e){a.runOnUiThread(()->{d.dismiss();a.js("toast('无法预览此 PDF，请用其他应用打开')");});}
                });
            }
        }
        Reader r=new Reader();
        previous.setOnClickListener(v->r.show(r.page-1));
        next.setOnClickListener(v->r.show(r.page+1));r.show(0);
    }
}
