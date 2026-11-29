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
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.*;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class HookEntry implements IXposedHookLoadPackage {
    // 用于存储动态读取的域名和关键词
    private static final Set<String> HOSTS = new HashSet<>(), KEYWORDS = new HashSet<>();
    private static long lastRefresh = 0;

    @Override
    public void handleLoadPackage(LoadPackageParam lpparam) {
        XposedBridge.log("AntiGambling 启动注入: " + lpparam.packageName);

        // 1. 拦截 loadUrl
        XposedHelpers.findAndHookMethod(WebView.class, "loadUrl", String.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String url = (String) param.args[0];
                WebView wv = (WebView) param.thisObject;
                if (url == null || wv == null) return;
                
                if (checkUrl(wv.getContext(), url)) {
                    param.setResult(null);
                    showWarning(wv, url);
                }
            }
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                String url = (String) param.args[0];
                WebView wv = (WebView) param.thisObject;
                // 页面加载后，偷偷检测正文
                if (url != null && url.startsWith("http")) {
                    checkContent(wv, url);
                }
            }
        });

        // 2. 拦截网页内跳转 (旧版 API)
        XposedHelpers.findAndHookMethod(WebView.class, "shouldOverrideUrlLoading", WebView.class, String.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String url = (String) param.args[1];
                WebView wv = (WebView) param.thisObject;
                if (url == null || wv == null) return;
                if (checkUrl(wv.getContext(), url)) {
                    param.setResult(true);
                    showWarning(wv, url);
                }
            }
        });

        // 3. 拦截网页内跳转 (新版 API，防变种跳转必备)
        try {
            XposedHelpers.findAndHookMethod(WebView.class, "shouldOverrideUrlLoading", WebView.class, WebResourceRequest.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    WebResourceRequest req = (WebResourceRequest) param.args[1];
                    WebView wv = (WebView) param.thisObject;
                    if (req == null || wv == null) return;
                    String url = req.getUrl().toString();
                    if (checkUrl(wv.getContext(), url)) {
                        param.setResult(true);
                        showWarning(wv, url);
                    }
                }
            });
        } catch (Throwable ignored) {}
    }
    // 匹配域名、URL特征 以及 URL里的关键词
private boolean checkUrl(Context ctx, String url) {
    if (url == null || !url.startsWith("http")) return false;
    refreshData(ctx);
    String lower = url.toLowerCase(Locale.ROOT);
    
    // 1. 匹配你添加的黑名单域名（哪怕它变成了变种域名，只要包含关键字就杀）
    for (String host : HOSTS) {
        if (lower.contains(host)) {
            XposedBridge.log("AntiGambling 域名命中: " + host);
            return true;
        }
    }
    
    // 2. 匹配特有的跳转特征 (针对随机生成的注册路径)
    if (lower.contains("entry/register") || lower.contains("i_code=")) {
        XposedBridge.log("AntiGambling 命中跳转特征: " + url);
        return true;
    }
    
    // 3. 匹配你添加的动态关键词
    for (String kw : KEYWORDS) {
        if (lower.contains(kw.toLowerCase(Locale.ROOT))) {
            XposedBridge.log("AntiGambling URL命中关键词: " + kw);
            return true;
        }
    }
    return false;
}

// 读取网页正文，检测内容
private void checkContent(WebView wv, String url) {
    // 延迟2秒等网页完全渲染，再抓取文字
    wv.postDelayed(() -> {
        try {
            wv.evaluateJavascript("(function(){return (document.title||'')+' '+(document.body?document.body.innerText:'');})()", value -> {
                if (value == null) return;
                String text = value.toLowerCase(Locale.ROOT);
                
                // 1. 内置的兜底特征词
                if (text.contains("博彩") || text.contains("赌博") || text.contains("百家乐") || text.contains("拉斯维加斯") || text.contains("注册送彩金")) {
                    XposedBridge.log("AntiGambling 网页正文命中内置词: " + url);
                    showWarning(wv, url);
                    return;
                }
                
                // 2. 匹配你在 App 里添加的动态关键词
                for (String kw : KEYWORDS) {
                    if (text.contains(kw.toLowerCase(Locale.ROOT))) {
                        XposedBridge.log("AntiGambling 网页正文命中关键词: " + kw);
                        showWarning(wv, url);
                        break;
                    }
                }
            });
        } catch (Throwable ignored) {}
    }, 2000);
}

// 读取 App 里的配置数据
private static void refreshData(Context ctx) {
    if (ctx == null || System.currentTimeMillis() - lastRefresh < 1000) return;
    lastRefresh = System.currentTimeMillis();
    
    try {
        Cursor c = ctx.getContentResolver().query(Uri.parse("content://com.example.antigambling.provider/hosts"), null, null, null, null);
        if (c != null) { HOSTS.clear(); while (c.moveToNext()) HOSTS.add(c.getString(0).toLowerCase(Locale.ROOT)); c.close(); }
    } catch (Throwable ignored) {}
    
    try {
        Cursor c = ctx.getContentResolver().query(Uri.parse("content://com.example.antigambling.provider/keywords"), null, null, null, null);
        if (c != null) { KEYWORDS.clear(); while (c.moveToNext()) KEYWORDS.add(c.getString(0)); c.close(); }
    } catch (Throwable ignored) {}
}
        // 弹窗 UI 代码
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
                msg.setText("检测到疑似赌博网站，并试图进行变种跳转：\n\n" + url + "\n\n请立刻停止访问，保护您的财产安全！");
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
                    wv.post(() -> {
                        wv.stopLoading();
                        if (wv.canGoBack()) wv.goBack(); else wv.loadUrl("about:blank");
                    });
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

            } catch (Exception e) {
                XposedBridge.log("AntiGambling 液态玻璃弹窗失败: " + e.getMessage());
            }
        });
    }
}
