package com.example.antigambling;

import android.app.AlertDialog;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;
import java.util.*;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class HookEntry implements IXposedHookLoadPackage {
    private static final Set<String> HOSTS = new HashSet<>();
    private static long last = 0;

    @Override
    public void handleLoadPackage(LoadPackageParam lpparam) {
        XposedHelpers.findAndHookMethod(WebView.class, "loadUrl", String.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String url = (String) param.args[0];
                WebView wv = (WebView) param.thisObject;
                if (url == null || wv == null) return;
                
                Context ctx = wv.getContext();
                if (System.currentTimeMillis() - last > 1000) {
                    last = System.currentTimeMillis();
                    try {
                        Cursor c = ctx.getContentResolver().query(Uri.parse("content://com.example.antigambling.provider/hosts"), null, null, null, null);
                        if (c != null) {
                            HOSTS.clear();
                            while (c.moveToNext()) HOSTS.add(c.getString(0));
                            c.close();
                        }
                    } catch (Exception ignored) {}
                }
                
                for (String host : HOSTS) {
                    if (url.contains(host)) {
                        param.setResult(null);
                        new Handler(Looper.getMainLooper()).post(() -> new AlertDialog.Builder(ctx)
                            .setTitle("⚠️ 高风险网站拦截")
                            .setMessage("检测到访问赌博网站：\n\n" + url + "\n\n请立刻离开！")
                            .setPositiveButton("关闭", null)
                            .setCancelable(false)
                            .show());
                        break;
                    }
                }
            }
        });
    }
}
