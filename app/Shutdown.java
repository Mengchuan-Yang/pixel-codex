package local.pixelagent.codex;

import android.os.SystemClock;
import android.widget.Button;
import android.widget.Toast;
import org.json.JSONObject;

/** Checks are scoped to one visible, user-initiated exit. No destructive fallback. */
final class Shutdown {
    interface Backend {
        JSONObject call(String action)throws Exception;
        boolean stop();
    }
    private final MainActivity host;
    private final Backend backend;
    private AppSheet dialog;
    private boolean busy,saving;
    private volatile int generation;
    private long deadline;

    Shutdown(MainActivity activity,Link link){
        this(activity,new Backend(){
            public JSONObject call(String action)throws Exception{
                String payload=new JSONObject().put("op","power").put("action",action).toString();
                JSONObject result=new JSONObject(link.exchange(payload));
                if(!result.optBoolean("ok"))throw new java.io.IOException(result.optString("error","状态未知"));
                return result.getJSONObject("data");
            }
            public boolean stop(){return PhonePower.stop(activity);}
        });
    }
    Shutdown(MainActivity activity,Backend api){host=activity;backend=api;}
    private void finish(String error){
        if(!busy)return;
        busy=false;
        generation++;
        if(dialog!=null){dialog.onClose=null;dialog.dismiss();dialog=null;}
        if(host.hasPage())host.js("window.powerBusy=false;window.reconnect&&reconnect()");
        if(error!=null)Toast.makeText(host,error,Toast.LENGTH_LONG).show();
        new Thread(()->{try{backend.call("cancel");}catch(Exception ignored){}},"exit-cancel").start();
    }
    void cancel(){finish(null);}
    void request(){
        if(busy)return;
        busy=true;
        saving=false;
        query("check",++generation);
    }
    private void query(String action,int ticket){
        new Thread(()->{
            try{
                if(ticket!=generation)return;
                JSONObject row=backend.call(action);
                host.runOnUiThread(()->{
                    if(ticket!=generation)return;
                    if(!host.hasPage()||!host.visibleForExit(dialog)){cancel();return;}
                    if(row.optBoolean("ready")){
                        if("reserve".equals(action))commit(ticket);
                        else query("reserve",ticket);
                    }else if(!saving)ask(row,ticket);
                    else if(row.optBoolean("approval")||row.optInt("external")>0)
                        finish("有待确认操作或独立终端任务，已暂停退出");
                    else if(SystemClock.elapsedRealtime()>=deadline)
                        finish("等待断点超时，已保留现场。请检查原会话");
                    else{
                        if(dialog!=null)dialog.setMessage("正在等 AI 完成安全断点…\n还在运行 "+row.optInt("active")+" 项，待核对 "+row.optInt("waiting")+" 项。\n取消退出不会撤回已发送的暂停请求。");
                        host.page.postDelayed(()->{if(generation==ticket)query("check",ticket);},1500);
                    }
                });
            }catch(Exception e){
                host.runOnUiThread(()->{
                    if(ticket==generation)finish("未退出 · "+(e.getMessage()==null?"请检查本机服务":e.getMessage()));
                });
            }
        },"exit-check").start();
    }
    private void ask(JSONObject row,int ticket){
        int tasks=row.optInt("active"),external=row.optInt("external");
        boolean blocked=row.optBoolean("approval")||external>0||tasks==0;
        dialog=new AppSheet(host,"关机退出",null,0);
        String message=external>0?"Termux 还有 "+external+" 个独立终端任务，无法从应用代存。请先在终端保存或结束，再退出。":
            row.optBoolean("approval")?"有任务等待确认，请先回到会话处理。":
            tasks==0?"本机操作仍在运行，请等操作完成后再退出。":
            "还有 "+tasks+" 项任务在执行。AI 会在适合暂停的位置记录进度和下一步，核对保存成功后关闭 Pixel Codex 和 Termux 的所有终端。下次打开可回到原对话继续。";
        dialog.setMessage(message);
        dialog.onClose=this::cancel;
        dialog.action(blocked?"知道了":"取消",false,this::cancel);
        if(!blocked){
            Button confirm=dialog.action("保存断点并退出",true,()->{});
            confirm.setFilterTouchesWhenObscured(true);
            confirm.setOnClickListener(v->{
                if(ticket!=generation||saving||!host.visibleForExit(dialog))return;
                saving=true;
                deadline=SystemClock.elapsedRealtime()+120000;
                confirm.setEnabled(false);
                dialog.setMessage("正在请求 AI 保存断点…");
                query("save",ticket);
            });
        }
        dialog.show();
    }
    private void commit(int ticket){
        // Flush the last local edit after the service has suspended dispatch.
        long start=SystemClock.elapsedRealtime();
        host.page.evaluateJavascript("Boolean(window.powerBusy&&state.hub&&save())",value->{
            if(ticket!=generation)return;
            if(SystemClock.elapsedRealtime()-start>1500||!"true".equals(value)||!host.visibleForExit(dialog)){finish("本地保存未完成，已取消退出");return;}
            if(dialog!=null){dialog.setCancelable(false);dialog.setMessage("已保存，正在关闭两个应用…");}
            new Thread(()->{
                if(ticket==generation&&!backend.stop())host.runOnUiThread(()->{
                    if(ticket==generation)finish("关机退出未完成，请核对 Pixel Codex 的 Root 权限");
                });
            },"exit-apps").start();
        });
    }
}
