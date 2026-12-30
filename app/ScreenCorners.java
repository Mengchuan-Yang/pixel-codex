package local.pixelagent.codex;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Display;
import android.view.RoundedCorner;
import android.view.WindowManager;
import android.view.WindowInsets;

/** Edge-to-edge panel geometry in window pixels, clockwise from top left. */
final class ScreenCorners {
    // Clockwise bit order is shared with the WebView.
    private static final int TL=1,TR=2,BR=4,BL=8;
    static final ScreenCorners NONE=new ScreenCorners(0,0,0,0,0);
    final float tl,tr,br,bl;
    final int smooth;

    private ScreenCorners(float tl,float tr,float br,float bl,int smooth){
        this.tl=tl;this.tr=tr;this.br=br;this.bl=bl;this.smooth=smooth;
    }
    private static float radius(WindowInsets insets,int position,int padding,float fitted){
        RoundedCorner c=insets.getRoundedCorner(position);
        if(padding!=0||c==null||c.getRadius()<=0)return 0;
        return fitted>0?fitted:c.getRadius();
    }
    static ScreenCorners read(MainActivity host,WindowInsets insets,Insets padding){
        Display display=host.getDisplay();
        int mask=0;
        float fitted=0;
        if("komodo".equals(Build.DEVICE)&&display!=null&&display.getDisplayId()==Display.DEFAULT_DISPLAY){
            // The Pixel 9 Pro XL mask spans 230 px at 1344, 173 at 1008.
            // Its four cubic segments fit a 146 px superellipse at 1008.
            // RoundedCorner's 115 px circle loses nearly 6 px at 45 degrees.
            Display.Mode mode=display.getMode();
            int width=Math.min(mode.getPhysicalWidth(),mode.getPhysicalHeight());
            fitted=Math.round(width*230f/1344f)*146f/173f;
            mask=TL|TR|BR|BL;
            // The split divider draws ordinary circles using the platform
            // radius, even though WindowInsets reports the same four corners.
            if(host.isInMultiWindowMode()){
                WindowManager manager=host.getWindowManager();
                Rect window=manager.getCurrentWindowMetrics().getBounds();
                Rect screen=manager.getMaximumWindowMetrics().getBounds();
                if(window.top!=screen.top)mask&=~(TL|TR);
                if(window.bottom!=screen.bottom)mask&=~(BL|BR);
                if(window.left!=screen.left)mask&=~(TL|BL);
                if(window.right!=screen.right)mask&=~(TR|BR);
            }
        }
        return new ScreenCorners(
            radius(insets,RoundedCorner.POSITION_TOP_LEFT,padding.left,(mask&TL)!=0?fitted:0),
            radius(insets,RoundedCorner.POSITION_TOP_RIGHT,padding.right,(mask&TR)!=0?fitted:0),
            radius(insets,RoundedCorner.POSITION_BOTTOM_RIGHT,padding.right,(mask&BR)!=0?fitted:0),
            radius(insets,RoundedCorner.POSITION_BOTTOM_LEFT,padding.left,(mask&BL)!=0?fitted:0),mask);
    }
    String arguments(){return tl+","+tr+","+br+","+bl+","+smooth;}

    GradientDrawable background(float top,int stroke,int tint){
        if((smooth&(BR|BL))==0||bl+br==0){
            GradientDrawable bg=new GradientDrawable();
            bg.setCornerRadii(new float[]{top,top,top,top,br,br,bl,bl});
            if(stroke>0)bg.setStroke(stroke,tint);
            return bg;
        }
        // Two tangent cubics per lower corner fit the same L2.31 curve as the
        // WebView and lens. Build once per size; draw the entire stroke inside.
        return new GradientDrawable(){
            final Path outline=new Path();
            final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onBoundsChange(Rect bounds){
                super.onBoundsChange(bounds);
                float w=bounds.width(),h=bounds.height(),t=Math.min(top,Math.min(w,h)/2);
                float l=Math.min(bl,Math.min(w/2,h-t)),r=Math.min(br,Math.min(w/2,h-t));
                outline.rewind();
                outline.moveTo(0,t);
                outline.arcTo(0,0,2*t,2*t,180,90,false);
                outline.lineTo(w-t,0);
                outline.arcTo(w-2*t,0,w,2*t,270,90,false);
                outline.lineTo(w,h-r);
                if((smooth&BR)==0)outline.arcTo(w-2*r,h-2*r,w,h,0,90,false);
                else{
                    outline.cubicTo(w,h-.762f*r,w-.0382f*r,h-.4802f*r,w-.2592f*r,h-.2592f*r);
                    outline.cubicTo(w-.4802f*r,h-.0382f*r,w-.762f*r,h,w-r,h);
                }
                outline.lineTo(l,h);
                if((smooth&BL)==0)outline.arcTo(0,h-2*l,2*l,h,90,90,false);
                else{
                    outline.cubicTo(.762f*l,h,.4802f*l,h-.0382f*l,.2592f*l,h-.2592f*l);
                    outline.cubicTo(.0382f*l,h-.4802f*l,0,h-.762f*l,0,h-l);
                }
                outline.close();
                rim.setColor(tint);rim.setStrokeWidth(2*stroke);rim.setStyle(Paint.Style.STROKE);
            }
            @Override public void draw(Canvas canvas){
                int save=canvas.save();
                canvas.clipPath(outline);
                super.draw(canvas);
                if(stroke>0)canvas.drawPath(outline,rim);
                canvas.restoreToCount(save);
            }
        };
    }

    static void lens(RuntimeShader shader,float tl,float tr,float br,float bl,boolean side,int smooth){
        shader.setFloatUniform("cornerRadii",tl,tr,br,bl);
        // CSS superellipse(1.208) uses exponent 2^1.208. The free edges stay circular.
        float n=2.31f;
        shader.setFloatUniform("cornerPowers",side&&tl>0&&(smooth&TL)!=0?n:0,0,
            !side&&br>0&&(smooth&BR)!=0?n:0,bl>0&&(smooth&BL)!=0?n:0);
    }
}
