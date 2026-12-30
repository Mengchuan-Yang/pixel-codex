package local.pixelagent.codex;

import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.view.View;
import android.webkit.WebView;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Kyant Backdrop's native Android lens, applied to the live surface below
 * a dialog. The controls themselves remain sharp in a separate window. */
final class SheetLens {
    private final MainActivity host;
    private RuntimeShader lens;
    private WebView source;
    // One compiled shader per Activity. The effect stores the geometry,
    // never the sampled pixels. RenderThread still samples every live frame.
    private final int[] at=new int[2],base=new int[2];
    private int width,height,x,y;
    private float density,bl,br;
    private int smooth;
    private RenderEffect effect;
    private boolean failed;
    SheetLens(MainActivity host){this.host=host;}
    RenderEffect activeEffect(){return source==null?null:effect;}
    void clear(){
        if(source!=null&&host.hasPage()&&host.page==source)source.setRenderEffect(null);
        source=null;
    }
    boolean refit(View panel,ScreenCorners edge){
        if(failed||!host.hasPage()||!host.liquid||!panel.isAttachedToWindow()||
            !host.page.isHardwareAccelerated()||panel.getWidth()==0||panel.getHeight()==0){
            clear();
            return false;
        }
        try{
            panel.getLocationOnScreen(at);host.page.getLocationOnScreen(base);
            float unit=host.getResources().getDisplayMetrics().density,r=Math.round(32*unit);
            // Fit the resting bounds, independent of the entrance translation.
            int dx=base[0]-at[0]+Math.round(panel.getTranslationX());
            int dy=base[1]-at[1]+Math.round(panel.getTranslationY());
            int w=panel.getWidth(),h=panel.getHeight();
            if(effect!=null&&width==w&&height==h&&x==dx&&y==dy&&density==unit&&
                bl==edge.bl&&br==edge.br&&smooth==edge.smooth){
                if(source!=host.page){
                    host.page.setRenderEffect(effect);
                    source=host.page;
                }
                return true;
            }
            if(lens==null){
                try(InputStream in=host.getAssets().open("vendor/backdrop-lens.agsl")){
                    lens=new RuntimeShader(new String(in.readAllBytes(),StandardCharsets.UTF_8)+
                        "uniform shader content; half4 main(float2 p){return content.eval(lensCoord(p));}");
                }
            }
            lens.setFloatUniform("size",(float)w,(float)h);
            lens.setFloatUniform("offset",(float)dx,(float)dy);
            ScreenCorners.lens(lens,r,r,edge.br,edge.bl,false,edge.smooth);
            lens.setFloatUniform("refractionHeight",16*unit);
            lens.setFloatUniform("refractionAmount",-25*unit);
            lens.setFloatUniform("depthEffect",.14f);
            RenderEffect next=RenderEffect.createChainEffect(
                RenderEffect.createRuntimeShaderEffect(lens,"content"),
                RenderEffect.createBlurEffect(6*unit,6*unit,Shader.TileMode.CLAMP));
            host.page.setRenderEffect(next);
            source=host.page;
            effect=next;width=w;height=h;x=dx;y=dy;density=unit;
            bl=edge.bl;br=edge.br;smooth=edge.smooth;
            return true;
        }catch(Exception unsupported){
            failed=true;clear();effect=null;
            android.util.Log.w("PixelCodex","Native lens unavailable",unsupported);
            return false;
        }
    }
}
