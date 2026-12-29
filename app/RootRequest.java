package local.pixelagent.codex;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.widget.Button;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** This native prompt accepts no command or arguments from the WebView. */
final class RootRequest {
    private static final AtomicBoolean pending = new AtomicBoolean();
    private static final String INFO =
        "向 Magisk 请求授予 Pixel Codex 超级用户权限。授权范围是整个应用。\n\n"
        + "本次只执行 id -u 验证权限。不会更改 Termux 授权或任务权限，也不会启动常驻 Root 进程。";
    private static final String WAIT = "等待超级用户管理器响应…";
    private final MainActivity activity;
    private final SharedPreferences history;
    private AlertDialog dialog;

    RootRequest(MainActivity activity) {
        this.activity = activity;
        history = activity.getSharedPreferences("root_check", Context.MODE_PRIVATE);
    }

    private String message() {
        long time = history.getLong("time", 0);
        String last = time == 0 ? "尚未验证" :
            "上次验证 · " + DateFormat.getDateTimeInstance().format(new Date(time))
            + "\n" + history.getString("result", "");
        return INFO + "\n\n" + (pending.get() ? WAIT : last);
    }

    void show() {
        if (dialog != null && dialog.isShowing()) return;
        int theme = activity.getResources().getConfiguration().isNightModeActive()
            ? android.R.style.Theme_Material_Dialog_Alert
            : android.R.style.Theme_Material_Light_Dialog_Alert;
        dialog = new AlertDialog.Builder(activity, theme)
            .setTitle("Pixel Codex · Root 权限").setMessage(message())
            .setNegativeButton("关闭", null)
            .setPositiveButton("请求并验证", null).create();
        dialog.show();
        Button action = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        action.setFilterTouchesWhenObscured(true);
        action.setEnabled(!pending.get());
        action.setOnClickListener(v -> {
            if (!dialog.getWindow().getDecorView().hasWindowFocus() || !pending.compareAndSet(false, true)) return;
            action.setEnabled(false);
            dialog.setMessage(message());
            new Thread(this::check, "root-check").start();
        });
    }

    private static String probe() {
        // Android app processes and Termux do not necessarily share PATH.
        for (String executable : new String[] {"su", "/debug_ramdisk/su", "/system/bin/su", "/system/xbin/su", "/sbin/su"}) {
            Process p;
            try {
                p = new ProcessBuilder(executable, "-c", "/system/bin/id -u").start();
            } catch (IOException | SecurityException unavailable) {
                continue;
            }
            try {
                p.getOutputStream().close();
                if (!p.waitFor(45, TimeUnit.SECONDS)) return "请求超时，未确认授权。";
                if (p.exitValue() != 0) return "未获授权或请求已取消。可在 Magisk 中核对。";
                String uid = new String(p.getInputStream().readNBytes(32), StandardCharsets.US_ASCII).trim();
                return "0".equals(uid) ? "验证成功 · UID 0" : "验证未通过，未收到 UID 0。";
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "验证已中止。";
            } catch (IOException e) {
                return "无法读取验证结果。";
            } finally {
                if (p.isAlive()) p.destroyForcibly();
            }
        }
        return "应用无法启动 su。请检查超级用户管理器。";
    }

    private void check() {
        String result = probe();
        history.edit().putString("result", result).putLong("time", System.currentTimeMillis()).apply();
        pending.set(false);
        activity.runOnUiThread(() -> {
            if (!activity.isDestroyed() && dialog != null && dialog.isShowing()) {
                dialog.setMessage(message());
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(true);
            }
        });
    }

    void close() {
        if (dialog != null) dialog.dismiss();
    }
}
