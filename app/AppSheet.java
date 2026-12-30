package local.pixelagent.codex;

import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import static android.view.ViewGroup.LayoutParams.*;

/** Native content uses the same palette, spacing and sheet shape as the chat. */
final class AppSheet extends Dialog {
    private final MainActivity host;
    private final LinearLayout panel, actions;
    private final TextView heading, message;
    private final View handle, content;
    private final FrameLayout root;
    private final int heightPercent;
    private Button primary;
    Runnable onTheme, onClose;
    private int dp(int value){return Math.round(value*host.getResources().getDisplayMetrics().density);}
    private int width,height,bottom;
    private ScreenCorners corners=ScreenCorners.NONE;
    boolean owns(View view){return content==view;}
    void refit(){resize();}


    AppSheet(MainActivity a,String title,View viewer,int percent){
        super(a,android.R.style.Theme_Translucent_NoTitleBar);
        host=a;heightPercent=percent;
        Window win=getWindow();
        win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        win.setDimAmount(.53f);win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        win.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS|WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
        win.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        win.setDecorFitsSystemWindows(false);
        win.setStatusBarColor(Color.TRANSPARENT);win.setNavigationBarColor(Color.TRANSPARENT);
        root=new FrameLayout(a);
        root.setOnClickListener(v->cancel());
        panel=new LinearLayout(a);panel.setClickable(true);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16),dp(10),dp(16),dp(22));
        root.addView(panel,new FrameLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        handle=new View(a);
        LinearLayout.LayoutParams grip=new LinearLayout.LayoutParams(dp(36),dp(4));
        grip.gravity=Gravity.CENTER_HORIZONTAL;panel.addView(handle,grip);
        heading=new TextView(a);heading.setText(title);heading.setTextSize(20);
        heading.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        heading.setMaxLines(2);heading.setEllipsize(TextUtils.TruncateAt.END);
        heading.setPadding(dp(12),dp(24),dp(12),dp(16));
        panel.addView(heading);
        message=new TextView(a);message.setTextSize(15);message.setLineSpacing(0,1.35f);
        message.setPadding(dp(12),0,dp(12),dp(10));
        if(viewer==null){
            ScrollView scroll=new ScrollView(a);scroll.addView(message);content=scroll;
        }else content=viewer;
        panel.addView(content,new LinearLayout.LayoutParams(MATCH_PARENT,percent==0?WRAP_CONTENT:0,1));
        actions=new LinearLayout(a);actions.setPadding(0,dp(16),0,0);
        panel.addView(actions,new LinearLayout.LayoutParams(MATCH_PARENT,WRAP_CONTENT));
        if(content instanceof VideoPlayer){
            for(View v:new View[]{heading,handle,actions})v.setVisibility(View.GONE);
            panel.setPadding(0,0,0,0);
        }
        setContentView(root);
        win.setLayout(MATCH_PARENT,MATCH_PARENT);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            root.setPadding(i.left,i.top+dp(12),i.right,0);
            corners=ScreenCorners.read(host,insets,i);
            bottom=i.bottom;
            if(content instanceof VideoPlayer)panel.setPadding(0,0,0,bottom);
            else panel.setPadding(dp(16),dp(10),dp(16),dp(22)+i.bottom);
            resize();
            if(panel.getWidth()>0&&host.sheet==this)material();
            return WindowInsets.CONSUMED;
        });
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            width=r-l;height=b-t;resize();
        });
        panel.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(host.sheet==this)material();
        });
        setOnDismissListener(d->{
            if(a.sheet==this)a.sheetLens.clear();
            if(a.sheet==this)a.sheet=null;
            if(onClose!=null)onClose.run();
        });
    }
    private void resize(){
        if(width<=0||height<=0)return;
        ViewGroup.LayoutParams lp=panel.getLayoutParams();
        int w=Math.min(dp(620),width-root.getPaddingLeft()-root.getPaddingRight());
        int h=heightPercent==0?WRAP_CONTENT:(height-root.getPaddingTop())*heightPercent/100;
        if(content instanceof VideoPlayer){
            VideoPlayer player=(VideoPlayer)content;
            int maxHeight=height-root.getPaddingTop()-bottom;
            if(player.large){
                w=width-root.getPaddingLeft()-root.getPaddingRight();
                h=maxHeight+bottom;
            }else{
                h=bottom+Math.min(maxHeight,Math.max(dp(196),Math.round(w/player.aspect)));
            }
            getWindow().setDimAmount(player.large?1f:.66f);
        }
        if(w!=lp.width||h!=lp.height){lp.width=w;lp.height=h;panel.setLayoutParams(lp);}
    }
    void heading(String text){heading.setText(text);}
    void setMessage(String text){message.setText(text);}
    Button action(String text,boolean accent,Runnable click){
        Button b=new Button(host,null,0);b.setAllCaps(false);b.setText(text);b.setTextSize(15);
        b.setGravity(Gravity.CENTER);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setMinHeight(dp(48));b.setPadding(dp(6),dp(8),dp(6),dp(8));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,WRAP_CONTENT,1);
        if(actions.getChildCount()!=0)lp.leftMargin=dp(8);
        actions.addView(b,lp);
        if(accent)primary=b;
        b.setOnClickListener(v->click.run());return b;
    }
    private GradientDrawable fill(int color,int radius){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;
    }
    private void material(){
        if(content instanceof VideoPlayer)return;
        ScreenCorners edge=panel.getWidth()==width?corners:ScreenCorners.NONE;
        boolean glass=host.sheetLens.refit(panel,edge);
        getWindow().setDimAmount(glass?.18f:.53f);
        int p=host.colors[0]&0xffffff;
        GradientDrawable bg=edge.background(dp(glass?32:28),glass?Math.max(1,dp(1)):0,
            host.darkMode?0x55ffffff:0xbcffffff);
        if(glass){
            bg.setOrientation(GradientDrawable.Orientation.TL_BR);
            bg.setColors(host.darkMode?new int[]{0x94374455,0x9c000000|p,0x91313545}:
                new int[]{0xcaffffff,0xac000000|p,0xc5eef2fa});
        }else bg.setColor(host.colors[0]);
        panel.setBackground(bg);
    }
    void refresh(){
        int[] c=host.colors;
        boolean video=content instanceof VideoPlayer;
        handle.setBackground(fill((c[2]&0xffffff)|0x26000000,4));
        if(video)panel.setBackground(fill(Color.BLACK,0));
        else if(host.sheet==this)material();
        heading.setTextColor(c[2]);message.setTextColor(c[3]);
        for(int i=0;i<actions.getChildCount();i++){
            Button b=(Button)actions.getChildAt(i);
            int fg=b==primary?c[5]:c[2];
            b.setTextColor(new android.content.res.ColorStateList(
                new int[][]{{-android.R.attr.state_enabled},{}},new int[]{(fg&0xffffff)|0x66000000,fg}));
            b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x26000000),
                fill(b==primary?c[4]:c[1],c[6]),null));
        }
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        getWindow().getInsetsController().setSystemBarsAppearance((video||host.darkMode)?0:mask,mask);
        if(onTheme!=null)onTheme.run();
    }
    @Override public void show(){
        if(host.sheet!=null&&host.sheet!=this){
            host.sheetLens.clear();
            host.sheet.dismiss();
        }
        host.sheet=this;
        super.show();refresh();
        panel.setTranslationY(dp(54));panel.setAlpha(0);
        panel.animate().translationY(0).alpha(1).setDuration(220).start();
    }
}
