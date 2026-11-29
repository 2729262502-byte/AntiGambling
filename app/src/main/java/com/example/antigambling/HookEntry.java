package com.example.antigambling;

import android.app.AlertDialog;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.net.URL;
import java.util.*;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class HookEntry implements IXposedHookLoadPackage {
    private static final Set<String> HOSTS = new HashSet<>(), KEYWORDS = new HashSet<>();
    private static long lastRefresh = 0;

    @Override
    public void handleLoadPackage(LoadPackageParam lpparam) {
        XposedBridge.log("AntiGambling 抓包版注入: " + lpparam.packageName);

        // 1. 抓底层 URL 网络请求
        try {
            XposedHelpers.findAndHookMethod(URL.class, "openConnection", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    URL url = (URL) param.thisObject;
                    if (url != null && checkUrl(url.toString())) {
                        XposedBridge.log("AntiGambling 拦截底层网络: " + url);
                        param.setThrowable(new IOException("AntiGambling Blocked")); // 掐断网络
                        showWarning(url.toString());
                    }
                }
            });
        } catch (Throwable t) {}

        // 2. 抓 OkHttp 请求 (很多App和浏览器用的底层网络库)
        try {
            XposedHelpers.findAndHookMethod("okhttp3.OkHttpClient", lpparam.classLoader, "newCall", "okhttp3.Request", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    Object request = param.args[0];
                    if (request != null) {
                        String url = (String) XposedHelpers.callMethod(request, "url");
                        if (url != null && checkUrl(url)) {
                            XposedBridge.log("AntiGambling 拦截OkHttp: " + url);
                            param.setResult(null);
                            showWarning(url);
                        }
                    }
                }
            });
        } catch (Throwable t) {}

        // 3. 兜底：拦截网页直接加载
        try {
            XposedHelpers.findAndHookMethod(WebView.class, "loadUrl", String.class, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    String url = (String) param.args[0];
                    if (url != null && checkUrl(url)) {
                        param.setResult(null);
                        if (param.thisObject instanceof WebView) {
                            ((WebView) param.thisObject).stopLoading();
                        }
                        showWarning(url);
                    }
                }
            });
        } catch (Throwable t) {}
    }
    private boolean checkUrl(String url) {
    if (url == null || !url.startsWith("http")) return false;
    
    Context ctx = AndroidAppHelper.currentApplication();
    if (ctx != null) refreshData(ctx);
    
    String lower = url.toLowerCase(Locale.ROOT);
    for (String host : HOSTS) {
        if (lower.contains(host)) {
            XposedBridge.log("AntiGambling 命中域名: " + host);
            return true;
        }
    }
    for (String kw : KEYWORDS) {
        if (lower.contains(kw.toLowerCase(Locale.ROOT))) {
            XposedBridge.log("AntiGambling 命中关键词: " + kw);
            return true;
        }
    }
    return false;
}

private static void refreshData(Context ctx) {
    if (ctx == null || System.currentTimeMillis() - lastRefresh < 1000) return;
    lastRefresh = System.currentTimeMillis();
    HOSTS.clear(); KEYWORDS.clear();
    try {
        Cursor c = ctx.getContentResolver().query(Uri.parse("content://com.example.antigambling.provider/hosts"), null, null, null, null);
        if (c != null) { while (c.moveToNext()) HOSTS.add(c.getString(0).toLowerCase(Locale.ROOT)); c.close(); }
    } catch (Throwable ignored) {}
    try {
        Cursor c = ctx.getContentResolver().query(Uri.parse("content://com.example.antigambling.provider/keywords"), null, null, null, null);
        if (c != null) { while (c.moveToNext()) KEYWORDS.add(c.getString(0)); c.close(); }
    } catch (Throwable ignored) {}
}
        private void showWarning(String url) {
        Context ctx = AndroidAppHelper.currentApplication();
        if (ctx == null) return;
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                android.app.Dialog dialog = new android.app.Dialog(ctx);
                dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
                GradientDrawable glassBg = new GradientDrawable();
                glassBg.setColor(Color.parseColor("#E61E1E1E"));
                glassBg.setCornerRadius(60f);
                glassBg.setStroke(3, Color.parseColor("#33FFFFFF"));
                LinearLayout layout = new LinearLayout(ctx);
                layout.setOrientation(LinearLayout.VERTICAL);
                layout.setBackground(glassBg);
                layout.setPadding(60, 60, 60, 40);
                
                TextView title = new TextView(ctx);
                title.setText("⚠️ 高危风险提醒");
                title.setTextColor(Color.WHITE);
                title.setTextSize(22f);
                title.setTypeface(null, android.graphics.Typeface.BOLD);
                title.setGravity(Gravity.CENTER);
                layout.addView(title);
                
                TextView msg = new TextView(ctx);
                msg.setText("检测到访问疑似赌博网站：\n\n" + url + "\n\n已强制拦截网络请求！");
                msg.setTextColor(Color.parseColor("#B0B0B0"));
                msg.setTextSize(16f);
                msg.setPadding(0, 40, 0, 60);
                layout.addView(msg);
                
                TextView btn = new TextView(ctx);
                GradientDrawable btnBg = new GradientDrawable();
                btnBg.setColor(Color.parseColor("#CCFFFFFF"));
                btnBg.setCornerRadius(40f);
                btn.setBackground(btnBg);
                btn.setText("我清醒了，立刻离开");
                btn.setTextColor(Color.BLACK);
                btn.setTextSize(18f);
                btn.setTypeface(null, android.graphics.Typeface.BOLD);
                btn.setGravity(Gravity.CENTER);
                btn.setPadding(0, 30, 0, 30);
                
                btn.setOnClickListener(v -> dialog.dismiss());
                layout.addView(btn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                
                dialog.setContentView(layout);
                dialog.setCancelable(false);
                Window window = dialog.getWindow();
                if (window != null) {
                    window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                        window.setBackgroundBlurRadius(80);
                    }
                    WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
                    lp.copyFrom(window.getAttributes());
                    lp.width = (int) (ctx.getResources().getDisplayMetrics().widthPixels * 0.85);
                    lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
                    window.setAttributes(lp);
                }
                dialog.show();
            } catch (Exception e) {
                XposedBridge.log("AntiGambling 弹窗失败: " + e.getMessage());
            }
        });
    }
}
