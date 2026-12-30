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
    private boolean failed;
    SheetLens(MainActivity host){this.host=host;}
    boolean attached(){return source!=null;}
    void clear(){
        if(source!=null&&host.hasPage()&&host.page==source)source.setRenderEffect(null);
        source=null;
    }
    boolean refit(View panel){
        clear();
        if(failed||!host.hasPage()||!host.liquid||!panel.isAttachedToWindow()||
            !host.page.isHardwareAccelerated()||panel.getWidth()==0||panel.getHeight()==0)return false;
        try{
            if(lens==null){
                try(InputStream in=host.getAssets().open("vendor/backdrop-lens.agsl")){
                    lens=new RuntimeShader(new String(in.readAllBytes(),StandardCharsets.UTF_8));
                }
            }
            int[] at=new int[2],base=new int[2];
            panel.getLocationOnScreen(at);host.page.getLocationOnScreen(base);
            float unit=host.getResources().getDisplayMetrics().density,r=32*unit;
            lens.setFloatUniform("size",(float)panel.getWidth(),(float)panel.getHeight());
            lens.setFloatUniform("offset",(float)(base[0]-at[0]),(float)(base[1]-at[1]));
            lens.setFloatUniform("cornerRadii",r,r,0f,0f);
            lens.setFloatUniform("refractionHeight",16*unit);
            lens.setFloatUniform("refractionAmount",-25*unit);
            lens.setFloatUniform("depthEffect",.14f);
            RenderEffect effect=RenderEffect.createChainEffect(
                RenderEffect.createRuntimeShaderEffect(lens,"content"),
                RenderEffect.createBlurEffect(6*unit,6*unit,Shader.TileMode.CLAMP));
            source=host.page;
            source.setRenderEffect(effect);
            return true;
        }catch(Exception unsupported){
            failed=true;clear();
            android.util.Log.w("PixelCodex","Native lens unavailable",unsupported);
            return false;
        }
    }
}
