package local.pixelagent.codex;

import android.animation.ValueAnimator;
import android.view.animation.PathInterpolator;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.MotionEvent;
import android.webkit.WebView;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Composite the stationary chat, moving lens, and sharp WebView in a single GPU pass.
 * No pixels leave this window. A new surface or content change drops the cache. */
final class PanelMotion {
    private final MainActivity host;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private int generation;
    private Bitmap base;
    private RuntimeShader lens;
    private String program;
    private int prepared,armed;
    private boolean horizontal;
    private ValueAnimator animation;
    private float start,downX,downY,lastX,lastY;
    private boolean dragging;
    private float extent;
    private volatile float shift;
    private int pointer;
    PanelMotion(MainActivity host){this.host=host;}
    private WebView page(){return host.page;}

    private static BitmapShader texture(Bitmap bitmap,Bitmap full){
        BitmapShader shader=new BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        shader.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        Matrix scale=new Matrix();
        scale.setScale(full.getWidth()/(float)bitmap.getWidth(),full.getHeight()/(float)bitmap.getHeight());
        shader.setLocalMatrix(scale);
        return shader;
    }

    // Three sliding box passes on a reduced grid approximate the 9.5dp
    // combined blur. The sharp text and the unoccluded chat stay full-size.
    private static void box(int[] src,int[] dst,int w,int h,int radius){
        int size=radius*2+1;
        for(int y=0;y<h;y++){
            int r=0,g=0,b=0;
            for(int x=-radius;x<w+radius;x++){
                int add=src[y*w+Math.min(w-1,Math.max(0,x))];
                r+=Color.red(add);g+=Color.green(add);b+=Color.blue(add);
                if(x<radius)continue;
                dst[(x-radius)*h+y]=Color.rgb(r/size,g/size,b/size);
                int sub=src[y*w+Math.max(0,x-radius*2)];
                r-=Color.red(sub);g-=Color.green(sub);b-=Color.blue(sub);
            }
        }
    }
    private static Bitmap soften(Bitmap image,float unit){
        int w=Math.max(1,image.getWidth()/8),h=Math.max(1,image.getHeight()/8);
        Bitmap small=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        new Canvas(small).drawBitmap(image,null,new Rect(0,0,w,h),new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] pixels=new int[w*h],temp=new int[w*h];
        small.getPixels(pixels,0,w,0,0,w,h);
        int radius=Math.max(1,Math.round(9.5f*unit/8-.5f));
        for(int i=0;i<3;i++){
            box(pixels,temp,w,h,radius);
            box(temp,pixels,h,w,radius);
        }
        small.setPixels(pixels,0,w,0,0,w,h);
        return small;
    }
    void prepare(int token){
        if(armed!=0||!host.hasPage()||!host.liquid||!page().isHardwareAccelerated()||!page().hasWindowFocus())return;
        clear();
        prepared=token;
        WebView view=page();
        int w=view.getWidth(),h=view.getHeight(),id=generation;
        if(w<=0||h<=0||(long)w*h>5000000)return;
        float unit=view.getResources().getDisplayMetrics().density;
        int[] xy=new int[2];
        view.getLocationInWindow(xy);
        Rect bounds=new Rect(xy[0],xy[1],xy[0]+w,xy[1]+h);
        try{
            Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            PixelCopy.request(host.getWindow(),bounds,image,status->{
                if(status!=PixelCopy.SUCCESS||id!=generation)return;
                worker.execute(()->{
                    try{
                        image.prepareToDraw();
                        Bitmap soft=soften(image,unit);
                        soft.prepareToDraw();
                        if(program==null)program=asset("vendor/backdrop-lens.agsl")+asset("panel.agsl");
                        RuntimeShader shader=new RuntimeShader(program);
                        shader.setInputShader("original",texture(image,image));
                        shader.setInputShader("content",texture(soft,image));
                        main.post(()->{
                            if(id!=generation||!host.hasPage()||view!=page())return;
                            base=image;lens=shader;
                            host.js("window.panelPrepared && panelPrepared("+token+")");
                        });
                    }catch(Exception unsupported){
                        android.util.Log.w("PixelCodex","Panel composition unavailable",unsupported);
                    }
                });
            },main);
            main.postDelayed(()->{if(id==generation&&armed==0)clear();},1800);
        }catch(IllegalArgumentException unavailable){clear();}
    }
    private String asset(String path)throws Exception{
        try(InputStream stream=host.getAssets().open(path)){
            return new String(stream.readAllBytes(),StandardCharsets.UTF_8);
        }
    }
    void arm(int token,float w,float h,boolean side){
        WebView v=page();
        if(token!=prepared||lens==null||armed!=0||!host.hasPage()||base.getWidth()!=v.getWidth()||
           base.getHeight()!=v.getHeight()||w<=0||h<=0||host.sheet!=null)return;
        float unit=v.getResources().getDisplayMetrics().density,r=(side?36:34)*unit;
        horizontal=side;
        extent=side?w:h;
        lens.setFloatUniform("size",w,h);
        lens.setFloatUniform("side",side?1f:0f);
        lens.setFloatUniform("offset",side?0:(w-v.getWidth())*.5f,side?0:h-v.getHeight());
        if(side)lens.setFloatUniform("cornerRadii",0,r,r,0);
        else lens.setFloatUniform("cornerRadii",r,r,0,0);
        lens.setFloatUniform("refractionHeight",16*unit);
        lens.setFloatUniform("refractionAmount",-25*unit);
        lens.setFloatUniform("depthEffect",.14f);
        armed=token;
        // Install the fully closed lens BEFORE the WebView makes its untransformed
        // sheet visible. A visual-state callback fences a future draw, not earlier
        // compositor frames (especially while Chromium is starting up).
        draw(extent);
        host.js("window.panelArmed && panelArmed("+token+")");
    }
    private void draw(float distance){
        shift=distance;
        lens.setFloatUniform("travel",horizontal?-distance:0,horizontal?0:distance);
        page().setRenderEffect(RenderEffect.createRuntimeShaderEffect(lens,"panel"));
    }
    void touch(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                downX=lastX=e.getX();downY=lastY=e.getY();pointer=e.getPointerId(0);break;
            case MotionEvent.ACTION_MOVE:
                int i=e.findPointerIndex(pointer);
                if(i<0)break;
                lastX=e.getX(i);lastY=e.getY(i);
                if(dragging)follow();
                break;
        }
    }
    private void follow(){
        float delta=horizontal?downX-lastX:lastY-downY;
        float d=start+delta;
        if(horizontal){
            d=Math.min(extent,Math.max(0,d));
            start=d-delta; // allow immediate reversal after hitting either end
        }else if(d<0)d=Math.max(-12*page().getResources().getDisplayMetrics().density,d*.1f);
        else d=Math.min(extent,d);
        if(d!=shift)draw(d);
    }
    private void cancel(){
        if(animation!=null){animation.removeAllListeners();animation.cancel();animation=null;}
    }
    void move(int token,String state){
        if(armed!=token||armed==0||!host.hasPage())return;
        cancel();
        dragging="hold".equals(state);
        if(dragging){start=shift;draw(shift);follow();return;}
        boolean close="close".equals(state);
        float end=close?extent:0;
        int id=generation;
        ValueAnimator anim=animation=ValueAnimator.ofFloat(shift,end);
        anim.setInterpolator(new PathInterpolator(.18f,.83f,.22f,1));
        anim.setDuration(Math.round(130+145*Math.min(1,Math.abs(end-shift)/extent)));
        anim.addUpdateListener(v->{if(v==animation&&host.hasPage())draw((float)v.getAnimatedValue());});
        anim.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator a){
                if(a!=animation)return;
                animation=null;
                if(close)host.js("window.panelClosed && panelClosed("+token+")");
            }
        });
        if("enter".equals(state)){
            page().postVisualStateCallback(id,new WebView.VisualStateCallback(){
                public void onComplete(long n){
                    if(n!=generation||anim!=animation||!host.hasPage())return;
                    anim.start();
                }
            });
        }else anim.start();
    }
    void finish(int token){
        if(token!=prepared)return;
        if(armed==0){clear();return;}
        if(token!=armed||!host.hasPage())return;
        dragging=false;
        cancel();
        int id=generation;
        page().postVisualStateCallback(id,new WebView.VisualStateCallback(){
            public void onComplete(long n){if(n==generation)clear();}
        });
    }
    void clear(){
        ++generation;
        cancel();
        if(armed!=0&&host.hasPage()&&host.sheetLens.activeEffect()==null)page().setRenderEffect(null);
        prepared=armed=0;dragging=false;base=null;lens=null;
    }
    void destroy(){clear();worker.shutdownNow();}
    boolean ready(){return armed!=0;}
    float position(){return shift;}
}
