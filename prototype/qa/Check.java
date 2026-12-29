package local.pixelagent.codexpreviewtest;
import android.app.*;
import android.os.*;
import android.content.Context;
import android.hardware.display.*;
import android.media.ImageReader;
import android.graphics.*;
import android.webkit.*;
import android.view.*;
import java.io.*;
import java.util.concurrent.*;
public class Check extends Instrumentation {
 WebView w;Presentation p;VirtualDisplay vd; ImageReader sink;String stats="";
 String part;
 public void onCreate(Bundle args){part=args.getString("part","all");start();}
 boolean test(String s){return part.equals("all")||part.equals(s);}
 public void onStart(){
  try{
   Activity visible=startActivitySync(new android.content.Intent(getTargetContext(),Preview.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
   runOnMainSync(()->{
    Context c=getTargetContext();
    sink=ImageReader.newInstance(1008,2244,PixelFormat.RGBA_8888,2);
    sink.setOnImageAvailableListener(r->{android.media.Image i=r.acquireLatestImage();if(i!=null)i.close();},new Handler(Looper.getMainLooper()));
    vd=c.getSystemService(DisplayManager.class).createVirtualDisplay("PreviewCheck",1008,2244,360,sink.getSurface(),DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION|DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY);
    p=new Presentation(c,vd.getDisplay(),android.R.style.Theme_Material_NoActionBar_Fullscreen);
    w=new WebView(p.getContext());w.getSettings().setJavaScriptEnabled(true);w.getSettings().setDomStorageEnabled(true);w.getSettings().setAllowFileAccess(false);w.getSettings().setBlockNetworkLoads(true);w.setOverScrollMode(2);
    p.setContentView(w);p.show();w.loadUrl("file:///android_asset/index.html");
   });
   SystemClock.sleep(840);
   stats+=js("localStorage.removeItem('pixel-preview-01');localStorage.length");SystemClock.sleep(350);runOnMainSync(()->w.reload());
   SystemClock.sleep(600);
   stats+=js("insets(66.22,24,false);systemMode(true);[innerWidth,innerHeight,state.skin,state.mode,state.projects.length]");
   if(test("cards"))checkCards();
   if(test("drag"))checkGestures();
   if(test("hub")){tap(696,2116);snap("hub");
   stats+=js("[state.hub,document.querySelectorAll('.tile').length]");
   longPress(232,1002);
   stats+=js("[state.pinnedTool,state.hub]");
   longPress(232,1002);
   stats+=js("[state.pinnedTool,state.hub]");
   tap(96,227);snap("side");
   stats+=js("body.classList.contains('drawer')");
   js("document.querySelector('#dock .profile').click()");snap("account");
   js("preferences()");snap("prefs");
   }
   if(test("scroll")){
   js("closePanel();actions.example()");SystemClock.sleep(320);
   swipe(1300,1190);stats+=js("current().title");
   swipe(1420,840);stats+=js("current().title");
   js("go(10);sc.scrollTop=0");SystemClock.sleep(350);swipe(1300,900);stats+=js("[current().title,sc.scrollTop,atEnd()]");
   js("sc.scrollTop=135");snap("fade");
   stats+=js("[sc.getBoundingClientRect().top,$('header').getBoundingClientRect().top,getComputedStyle(sc).maskImage,document.elementFromPoint(42,96).closest('button')?.dataset.a]");
   tap(101,1989);snap("plus");
   stats+=js("[body.classList.contains('attaching'),$('#attach').getBoundingClientRect().width,$('#attach').getBoundingClientRect().height]");
   swipe(1630,1190);stats+=js("$('#attachList')?.scrollTop");tap(910,813);
   js("systemMode(false)");snap("fadeLight");
   js("toEnd()");SystemClock.sleep(400);swipe(1500,980);stats+=js("[current().title,sc.scrollTop,atEnd()]");
   }
   if(test("main")){
   String source;
   try(InputStream f=getTargetContext().getAssets().open("verify.js")){source=new String(f.readAllBytes(),"UTF-8");}
   stats+=js(source);
   if(part.equals("all")){snap("full");
   js("systemMode(false)");snap("light");
   js("drawer()");snap("multi");
   js("settings()");snap("settings");}
   js("closePanel();dispatchAction('thread:0:10');sc.scrollTop=141;input.value='保存测试';input.oninput();save();location.reload()");
   SystemClock.sleep(850);
   stats+=js("[current().title,input.value,state.projects.length,proj().collapsed,state.mode]");
   stats+=js("projects();state.projects.forEach(p=>p.collapsed=false);refreshTrees();'layout tests'");
   for(int[] size:new int[][]{{720,1280},{1008,850},{2244,1008},{1008,2244}}){
    runOnMainSync(()->{ViewGroup.LayoutParams lp=w.getLayoutParams();lp.width=size[0];lp.height=size[1];w.setLayoutParams(lp);});
    SystemClock.sleep(400);
    if(size[0]==2244)js("insets(0,24,false)");
    else js("insets(66.22,24,false)");
    stats+=js("[innerWidth,innerHeight,...['codex','pixel','ink'].map(s=>{state.skin=s;theme();return [document.body.scrollWidth<=innerWidth,$('#catalogScroll').clientHeight>40,$('#composer').getBoundingClientRect().bottom<=innerHeight,$('#catalogScroll').scrollWidth<=$('#catalogScroll').clientWidth]})]");
    stats+=js("(()=>{showHub();let fits=$('#tiles').scrollWidth<=$('#tiles').clientWidth;go(10);attachments();let box=$('#attach').getBoundingClientRect();hideMenu();projects();return [fits,box.top>=0,box.right<=innerWidth,box.height>75]})()");
   }
   }
   runOnMainSync(()->{p.dismiss();w.destroy();vd.release();sink.close();visible.finish();});
  } catch(Throwable t){stats+=android.util.Log.getStackTraceString(t);}
  Bundle result=new Bundle();result.putString("stream",stats);finish(-1,result);
 }
 String js(String script)throws Exception{
  ArrayBlockingQueue<String> q=new ArrayBlockingQueue<>(1);runOnMainSync(()->w.evaluateJavascript(script,x->q.add(String.valueOf(x))));return "\n"+q.poll(2,TimeUnit.SECONDS);
 }
 void snap(String name)throws Exception{
  SystemClock.sleep(355);Bitmap b=Bitmap.createBitmap(1008,2244,Bitmap.Config.ARGB_8888);
  CountDownLatch lat=new CountDownLatch(1);runOnMainSync(()->PixelCopy.request(p.getWindow(),b,r->lat.countDown(),new Handler(Looper.getMainLooper())));lat.await(1,TimeUnit.SECONDS);try(FileOutputStream f=getTargetContext().openFileOutput(name+".png",0)){b.compress(Bitmap.CompressFormat.PNG,100,f);}b.recycle();
 }
 void confirm(String label,String expression)throws Exception{
  String value=js(expression).trim();
  stats+="\n"+label+" "+value;
  if(!value.equals("true"))throw new AssertionError(label);
 }
 void checkCards()throws Exception{
  js("state.skin='pixel';theme();go(0);fresh()");
  snap("cards");
  String center=js("Math.round($('.suggest').getBoundingClientRect().top*devicePixelRatio+72)").trim();
  tap(448,Integer.parseInt(center));snap("expanded");
  confirm("open cards","deckOpen&&document.querySelectorAll('.idea').length===3");
  swipe(720,1160);confirm("scroll cards","deckOpen&&current().title==='新对话'");
  js("navigateBack()");swipe(700,820);
  confirm("short pull keeps blank","current().title==='新对话'");
  long t=SystemClock.uptimeMillis();touch(t,0,470,630);
  for(int i=1;i<=20;i++){SystemClock.sleep(17);touch(t,2,470,630+i*17);}
  snap("prior");
  confirm("preview older","prior.classList.contains('ready')&&prior.textContent.includes('上拉新建对话')");
  touch(t,1,470,970);SystemClock.sleep(420);
  confirm("blank to previous","state.tid===0");
  swipe(655,1055);confirm("second older","state.tid===1");
  js("go(10);sc.scrollTop=500");SystemClock.sleep(400);swipe(650,880);
  confirm("middle scroll","state.tid===10&&sc.scrollTop>0");
  js("sc.scrollTop=44");SystemClock.sleep(450);swipe(550,1260);
  confirm("continuous pull","state.tid===11");
  js("go(12)");SystemClock.sleep(300);swipe(700,1180);
  confirm("earliest","state.tid===12&&state.pid===0");
  js("go(null);state.skin='codex';theme()");
 }
 void dragTo(long t,int from,int to,int steps,int pause){
  for(int i=1;i<=steps;i++){SystemClock.sleep(pause);touch(t,2,from+(to-from)*i/steps,1050);}
 }
 void checkDrawer(String name,int shift,boolean moving)throws Exception{
  String measured=js("(()=>{const r=aside.getBoundingClientRect(),x=r.right*devicePixelRatio,p=r.right/r.width,s=Number(getComputedStyle(shade).opacity),a=Number(getComputedStyle(document.querySelector('#list')).opacity);return [Math.round(x),s,a,Math.abs(x-("+shift+"))<6&&Math.abs(s-p)<.025&&Math.abs(a-(1-.35*(1-p)**2))<.025&&body.classList.contains('sliding')==="+moving+"&&sc.scrollTop>100]})()");
  stats+="\n"+name+measured;
  if(!measured.endsWith("true]"))throw new AssertionError(name+measured);
 }
 void checkGestures()throws Exception{
  js("go(10);sc.scrollTop=156");SystemClock.sleep(420);
  long t=SystemClock.uptimeMillis();touch(t,0,90,1050);
  dragTo(t,90,292,9,19);SystemClock.sleep(100);checkDrawer("quarter",202,true);
  dragTo(t,292,510,10,19);snap("half");checkDrawer("half hold",420,true);
  dragTo(t,510,700,9,19);SystemClock.sleep(100);checkDrawer("three quarters",610,true);
  dragTo(t,700,250,14,19);SystemClock.sleep(150);checkDrawer("reverse",160,true);
  touch(t,1,250,1050);SystemClock.sleep(340);checkDrawer("cancel short",0,false);
  t=SystemClock.uptimeMillis();touch(t,0,100,1050);dragTo(t,100,620,20,18);
  SystemClock.sleep(140);touch(t,1,620,1050);SystemClock.sleep(340);checkDrawer("open",810,false);
  t=SystemClock.uptimeMillis();touch(t,0,760,1050);dragTo(t,760,350,15,19);SystemClock.sleep(120);
  checkDrawer("closing",400,true);touch(t,3,350,1050);SystemClock.sleep(340);checkDrawer("cancel close",810,false);
  t=SystemClock.uptimeMillis();touch(t,0,770,1050);dragTo(t,770,170,19,19);touch(t,1,170,1050);SystemClock.sleep(340);
  checkDrawer("closed",0,false);
  t=SystemClock.uptimeMillis();touch(t,0,110,1050);dragTo(t,110,405,6,10);touch(t,1,405,1050);SystemClock.sleep(340);
  checkDrawer("flick",810,false);
  tap(940,1020);SystemClock.sleep(340);checkDrawer("shade tap",0,false);
  js("go(null)");
 }
 void longPress(int x,int y){long t=SystemClock.uptimeMillis();touch(t,0,x,y);SystemClock.sleep(690);touch(t,1,x,y);SystemClock.sleep(300);}
 void tap(int x,int y){long t=SystemClock.uptimeMillis();touch(t,0,x,y);SystemClock.sleep(100);touch(t,1,x,y);}
 void swipe(int a,int b){long t=SystemClock.uptimeMillis();touch(t,0,460,a);for(int i=1;i<=24;i++){SystemClock.sleep(17);touch(t,2,460,a+(b-a)*i/24);}touch(t,1,460,b);SystemClock.sleep(380);}
 void touch(long t,int action,int x,int y){runOnMainSync(()->{MotionEvent m=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,x,y,0);m.setSource(InputDevice.SOURCE_TOUCHSCREEN);w.dispatchTouchEvent(m);m.recycle();});}
}
