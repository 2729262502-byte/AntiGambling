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
import java.net.URL;
import java.net.SocketException;
import java.util.*;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class HookEntry implements IXposedHookLoadPackage {
    private static final Set<String> HOSTS = new HashSet<>(), KEYWORDS = new HashSet<>();
    private static long lastRefresh = 0;

    @Override
    public void handleLoadPackage(LoadPackageParam lpparam) {
        XposedBridge.log("AntiGambling 抓包版注入: " + lpparam.packageName);

        // 1. 底层网络拦截（抓包）
        try {
            XposedHelpers.findAndHookMethod(URL.class, "openConnection", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    URL url = (URL) param.thisObject;
                    if (url != null && checkUrl(null, url.toString())) {
                        XposedBridge.log("AntiGambling 底层拦截: " + url);
                        param.setThrowable(new SocketException("Blocked"));
                    }
                }
            });
        } catch (Throwable t) {}
            // 2. WebView 网页加载拦截
    try {
        XposedHelpers.findAndHookMethod(WebView.class, "loadUrl", String.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) {
                String url = (String) param.args[0];
                WebView wv = (WebView) param.thisObject;
                if (url != null && wv != null && checkUrl(wv.getContext(), url)) {
                    param.setResult(null);
                    wv.stopLoading();
                    wv.loadUrl("about:blank");
                    showWarning(wv, url);
                }
            }
            @Override protected void afterHookedMethod(MethodHookParam param) {
                String url = (String) param.args[0];
                WebView wv = (WebView) param.thisObject;
                if (url != null && url.startsWith("http")) checkContent(wv, url);
            }
        });
    } catch (Throwable t) {}

    try {
        XposedHelpers.findAndHookMethod(WebView.class, "postUrl", String.class, byte[].class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) {
                String url = (String) param.args[0];
                WebView wv = (WebView) param.thisObject;
                if (url != null && wv != null && checkUrl(wv.getContext(), url)) {
                    param.setResult(null);
                    wv.stopLoading();
                    showWarning(wv, url);
                }
            }
        });
    } catch (Throwable t) {}
    
    try {
        XposedHelpers.findAndHookMethod(WebView.class, "loadDataWithBaseURL", String.class, String.class, String.class, String.class, String.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) {
                String baseUrl = (String) param.args[0];
                WebView wv = (WebView) param.thisObject;
                if (baseUrl != null && wv != null && checkUrl(wv.getContext(), baseUrl)) {
                    param.setResult(null);
                    wv.stopLoading();
                    showWarning(wv, baseUrl);
                }
            }
        });
    } catch (Throwable t) {}
    }
    private boolean checkUrl(Context ctx, String url) {
    if (url == null || !url.startsWith("http")) return false;
    if (ctx != null) refreshData(ctx);
    String lower = url.toLowerCase(Locale.ROOT);
    for (String host : HOSTS) {
        if (lower.contains(host)) return true;
    }
    for (String kw : KEYWORDS) {
        if (lower.contains(kw.toLowerCase(Locale.ROOT))) return true;
    }
    return false;
}

private void checkContent(WebView wv, String url) {
    wv.postDelayed(() -> {
        try {
            String js = "(function(){try{return (document.title||'')+' '+(document.body?document.body.innerText:'');}catch(e){return '';}})()";
            wv.evaluateJavascript(js, value -> {
                if (value == null || value.equals("null")) return;
                String text = value.toLowerCase(Locale.ROOT);
                String[] words = {"博彩", "赌博", "百家乐", "拉斯维加斯", "注册送彩金", "老虎机", "娱乐城"};
                for (String w : words) {
                    if (text.contains(w)) {
                        showWarning(wv, url);
                        return;
                    }
                }
                for (String kw : KEYWORDS) {
                    if (text.contains(kw.toLowerCase(Locale.ROOT))) {
                        showWarning(wv, url);
                        break;
                    }
                }
            });
        } catch (Throwable t) {}
    }, 2000);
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
        private void showWarning(WebView wv, String url) {
        Context ctx = wv.getContext();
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
                msg.setText("检测到访问赌博网站：\n\n" + url + "\n\n已强制拦截！");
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
                btn.setOnClickListener(v -> {
                    dialog.dismiss();
                    wv.post(() -> { wv.stopLoading(); if (wv.canGoBack()) wv.goBack(); else wv.loadUrl("about:blank"); });
                });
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
            } catch (Exception e) {}
        });
    }
}
