package local.pixelagent.codexqa200;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
public class SplitPeer extends Activity {
    static volatile SplitPeer instance;
    static volatile boolean visible;
    public void onCreate(Bundle state){
        super.onCreate(state);instance=this;
        TextView v=new TextView(this);v.setGravity(17);v.setText("Pixel Codex QA · 分屏测试");
        v.setTextColor(0xffb2b5be);v.setBackgroundColor(0xff19202a);setContentView(v);
    }
    public void onStart(){super.onStart();visible=true;}
    public void onStop(){visible=false;super.onStop();}
    static void leave(){if(instance!=null)instance.finishAndRemoveTask();}
}