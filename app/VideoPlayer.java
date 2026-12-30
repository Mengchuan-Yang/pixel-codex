package local.pixelagent.codex;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.text.TextUtils;
import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.widget.*;
import static android.view.ViewGroup.LayoutParams.*;

/** The picture and all controls share a single, aspect-fitted sheet. */
final class VideoPlayer extends FrameLayout {
    private final VideoView video;
    private final FrameLayout overlay;
    private final AppSheet sheet;
    private final SeekBar track;
    private final TextView elapsed,total;
    private final Icon toggle,expand;
    private final ProgressBar spinner;
    private boolean prepared,dragging,ended;
    boolean large;
    float aspect=16f/9;
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}

    VideoPlayer(MainActivity a,String name,Runnable release){
        super(a);
        sheet=new AppSheet(a,name,this,80);
        setBackgroundColor(Color.BLACK);
        video=new VideoView(a);
        addView(video,new LayoutParams(MATCH_PARENT,MATCH_PARENT,Gravity.CENTER));
        spinner=new ProgressBar(a);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(Color.WHITE));
        addView(spinner,new LayoutParams(dp(30),dp(30),Gravity.CENTER));
        overlay=new FrameLayout(a);
        addView(overlay,new LayoutParams(MATCH_PARENT,MATCH_PARENT));
        LinearLayout title=row(true);
        Icon close=new Icon("关闭",0);
        close.setOnClickListener(v->sheet.dismiss());
        title.addView(close,dp(48),dp(48));
        TextView label=text(name,15);
        label.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        label.setGravity(Gravity.CENTER);
        title.addView(label,new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
        expand=new Icon("全屏",1);
        expand.setOnClickListener(v->fullscreen(!large));
        title.addView(expand,dp(48),dp(48));

        LinearLayout transport=new LinearLayout(a);
        transport.setGravity(Gravity.CENTER);
        overlay.addView(transport,new LayoutParams(WRAP_CONTENT,WRAP_CONTENT,Gravity.CENTER));
        Icon back=new Icon("后退十秒",2),forward=new Icon("快进十秒",3);
        back.setOnClickListener(v->skip(-10000));
        forward.setOnClickListener(v->skip(10000));
        toggle=new Icon("暂停",4);
        toggle.setOnClickListener(v->toggle());
        transport.addView(back,dp(58),dp(54));
        LinearLayout.LayoutParams center=new LinearLayout.LayoutParams(dp(60),dp(60));
        center.setMargins(dp(12),0,dp(12),0);
        transport.addView(toggle,center);
        transport.addView(forward,dp(58),dp(54));
        transport.setVisibility(INVISIBLE);

        LinearLayout bottom=row(false);
        elapsed=text("0:00",12);total=text("0:00",12);
        elapsed.setPadding(dp(12),0,0,0);total.setPadding(0,0,dp(12),0);
        bottom.addView(elapsed);
        track=new SeekBar(a);
        track.setMinWidth(0);track.setMax(1);track.setEnabled(false);
        track.setContentDescription("播放进度");
        track.setProgressTintList(ColorStateList.valueOf(Color.WHITE));
        track.setProgressBackgroundTintList(ColorStateList.valueOf(0x66ffffff));
        track.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        track.setSplitTrack(false);
        bottom.addView(track,new LinearLayout.LayoutParams(0,dp(48),1));
        bottom.addView(total);
        track.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){dragging=true;removeCallbacks(hide);}
            public void onProgressChanged(SeekBar b,int value,boolean user){
                if(!user)return;
                elapsed.setText(Outputs.clock(value));
                if(!dragging&&prepared)seek(value);
            }
            public void onStopTrackingTouch(SeekBar b){dragging=false;if(prepared)seek(b.getProgress());}
        });
        setOnClickListener(v->{
            if(overlay.getVisibility()==VISIBLE&&prepared&&video.isPlaying())conceal();
            else show(3000);
        });
        video.setOnPreparedListener(mp->{
            prepared=true;
            spinner.setVisibility(GONE);transport.setVisibility(VISIBLE);
            int duration=video.getDuration();
            track.setMax(Math.max(1,duration));
            track.setEnabled(duration>0);
            total.setText(Outputs.clock(Math.max(0,duration)));
            removeCallbacks(tick);show(3000);post(tick);
        });
        // VideoView measures the display aspect, including any rotation metadata.
        video.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(!prepared||r<=l||b<=t)return;
            float ratio=(float)(r-l)/(b-t);
            if(Math.abs(aspect-ratio)>.01f){aspect=ratio;sheet.refit();}
        });
        video.setOnCompletionListener(mp->{ended=true;show(0);});
        video.setOnErrorListener((player,what,extra)->{
            sheet.dismiss();a.js("toast('视频读取或解码中断，请重试或用其他应用打开')");return true;
        });
        sheet.onClose=()->{
            removeCallbacks(hide);removeCallbacks(tick);
            overlay.animate().cancel();release.run();video.stopPlayback();
        };
        sheet.setOnKeyListener((d,key,event)->{
            if(key!=KeyEvent.KEYCODE_BACK||!large)return false;
            if(event.getAction()==KeyEvent.ACTION_UP)fullscreen(false);
            return true;
        });
    }
    void open(Uri uri){sheet.show();video.setVideoURI(uri);video.start();}
    private LinearLayout row(boolean top){
        LinearLayout row=new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(4),dp(top?3:20),dp(4),dp(top?20:3));
        row.setBackground(new GradientDrawable(top?GradientDrawable.Orientation.TOP_BOTTOM:
            GradientDrawable.Orientation.BOTTOM_TOP,new int[]{0xab000000,0x57000000,0}));
        overlay.addView(row,new LayoutParams(MATCH_PARENT,WRAP_CONTENT,top?Gravity.TOP:Gravity.BOTTOM));
        return row;
    }
    private TextView text(String value,int size){
        TextView t=new TextView(getContext());
        t.setText(value);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setSingleLine();
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        t.setFontFeatureSettings("tnum");t.setShadowLayer(dp(3),0,1,0x88000000);
        return t;
    }
    private void fullscreen(boolean value){
        large=value;expand.setContentDescription(large?"退出全屏":"全屏");expand.invalidate();
        WindowInsetsController bars=sheet.getWindow().getInsetsController();
        if(bars!=null){
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            if(large)bars.hide(WindowInsets.Type.systemBars());else bars.show(WindowInsets.Type.systemBars());
        }
        sheet.refit();show(3000);
    }
    private void seek(int pos){
        boolean resume=ended;
        ended=false;video.seekTo(pos);
        if(resume)video.start();
        show(3000);
    }
    private void skip(int delta){
        int target=Math.max(0,Math.min(video.getDuration(),video.getCurrentPosition()+delta));
        seek(target);
    }
    private void toggle(){
        if(!prepared)return;
        if(video.isPlaying())video.pause();
        else{if(ended)video.seekTo(0);ended=false;video.start();}
        show(3000);
    }
    private void sync(){
        boolean playing=video.isPlaying()&&!ended;
        String desc=playing?"暂停":ended?"重新播放":"播放";
        if(!desc.contentEquals(toggle.getContentDescription())){
            toggle.setContentDescription(desc);toggle.invalidate();
        }
        if(!dragging){
            int pos=ended?video.getDuration():video.getCurrentPosition();
            track.setProgress(pos);
            elapsed.setText(Outputs.clock(Math.max(0,pos)));
        }
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            if(!sheet.isShowing())return;
            if(overlay.getVisibility()==VISIBLE)sync();
            postDelayed(this,250);
        }
    };
    private final Runnable hide=this::conceal;
    private void conceal(){
        if(dragging||ended||!video.isPlaying()||getContext().getSystemService(AccessibilityManager.class).isTouchExplorationEnabled())return;
        overlay.animate().cancel();
        overlay.animate().alpha(0).setDuration(190).withEndAction(()->overlay.setVisibility(INVISIBLE)).start();
    }
    void show(int delay){
        removeCallbacks(hide);
        overlay.animate().cancel();overlay.setVisibility(VISIBLE);
        overlay.animate().alpha(1).setDuration(140).start();
        if(prepared)sync();
        if(delay>0)postDelayed(hide,delay);
    }

    private final class Icon extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int kind;
        Icon(String label,int kind){
            super(VideoPlayer.this.getContext());this.kind=kind;
            setContentDescription(label);setFocusable(true);
            setBackground(new RippleDrawable(ColorStateList.valueOf(0x35ffffff),null,null));
            setLayerType(LAYER_TYPE_SOFTWARE,null);
        }
        @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
        @Override protected void onDraw(Canvas c){
            c.translate(getWidth()/2f,getHeight()/2f);
            float d=getResources().getDisplayMetrics().density;c.scale(d,d);
            Paint p=paint;p.reset();p.setAntiAlias(true);p.setColor(Color.WHITE);
            p.setShadowLayer(3,0,1,0x99000000);
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeWidth(2);
            p.setStyle(Paint.Style.STROKE);
            if(kind==0){
                c.drawLine(-6,-6,6,6,p);c.drawLine(-6,6,6,-6,p);
            }else if(kind==1){
                for(int i=0;i<4;i++){
                    int x=large?4:9,y=large?9:4;
                    c.drawLine(x,x,x,y,p);c.drawLine(x,x,y,x,p);c.rotate(90);
                }
            }else if(kind==2||kind==3){
                c.save();
                if(kind==3)c.scale(-1,1);
                c.drawArc(-12,-11,12,13,-97,314,false,p);
                c.drawLine(1,-15,-4,-11,p);c.drawLine(1,-7,-4,-11,p);
                c.restore();p.setStyle(Paint.Style.FILL);p.setTextSize(10);p.setFakeBoldText(true);
                p.setTextAlign(Paint.Align.CENTER);c.drawText("10",0,5,p);
            }else{
                p.setStyle(Paint.Style.FILL);p.clearShadowLayer();p.setColor(0x66000000);
                c.drawCircle(0,0,28,p);p.setColor(Color.WHITE);
                if("暂停".contentEquals(getContentDescription())){
                    c.drawRoundRect(-8,-10,-2,10,1.5f,1.5f,p);c.drawRoundRect(2,-10,8,10,1.5f,1.5f,p);
                }else{
                    p.setStyle(Paint.Style.FILL_AND_STROKE);
                    Path path=new Path();path.moveTo(-6,-10);path.lineTo(10,0);path.lineTo(-6,10);
                    path.close();c.drawPath(path,p);
                }
            }
        }
    }
}
