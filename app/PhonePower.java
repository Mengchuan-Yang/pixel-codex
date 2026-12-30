package local.pixelagent.codex;

import android.content.Context;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

/** Fixed device operations only. No shell input comes from the page or the model. */
final class PhonePower {
    private static final String TERMUX=" --user 0 -n com.termux/.app.TermuxService -a com.termux.";
    private static final String HOME="/data/data/com.termux/files/home";
    private static final String START="/system/bin/am start-foreground-service"+TERMUX+"service_wake_lock"
        +" && /system/bin/am startservice"+TERMUX+"service_execute"
        +" -d com.termux.file:"+HOME+"/.local/lib/pixel-codex/control"
        +" --esa com.termux.execute.arguments start --ez com.termux.execute.background true"
        +" --es com.termux.execute.cwd "+HOME;
    private static final String STOP="/system/bin/am force-stop --user 0 com.termux"
        +" && /system/bin/am force-stop --user 0 local.pixelagent.codex";
    static boolean linked(Context c){
        return new File(c.getApplicationInfo().dataDir,"pixel.linked").isFile()
            && new File(c.getApplicationInfo().dataDir,"pixel.pair").isFile()
            && android.os.Process.myUid()<100000;
    }
    private static boolean run(String fixed,int seconds){
        for(String path:new String[]{"su","/debug_ramdisk/su","/system/bin/su","/system/xbin/su","/sbin/su"}){
            Process process;
            try{process=new ProcessBuilder(path,"-c",fixed).redirectErrorStream(true).start();}
            catch(IOException|SecurityException missing){continue;}
            try{
                process.getOutputStream().close();
                if(!process.waitFor(seconds,TimeUnit.SECONDS)||process.exitValue()!=0)return false;
                String output=new String(process.getInputStream().readNBytes(4096),java.nio.charset.StandardCharsets.UTF_8);
                return !output.contains("Error:")&&!output.contains("Exception");
            }catch(InterruptedException e){Thread.currentThread().interrupt();return false;}
            catch(IOException failure){return false;}
            finally{if(process.isAlive())process.destroyForcibly();}
        }
        return false;
    }
    static boolean wake(Context c){
        if(!linked(c))return false;
        boolean ready=run(START,45);
        c.getSharedPreferences("root_check",Context.MODE_PRIVATE).edit()
            .putString("result",ready?"已通过 Root 请求启动 Termux 和唤醒锁":"未能唤起 Termux，请核对 Root 授权和本机安装")
            .putLong("time",System.currentTimeMillis()).apply();
        return ready;
    }
    static void release(Context c){
        if(linked(c))run("/system/bin/am startservice"+TERMUX+"service_wake_unlock",6);
    }
    static boolean stop(Context c){return linked(c)&&run(STOP,6);}
}
