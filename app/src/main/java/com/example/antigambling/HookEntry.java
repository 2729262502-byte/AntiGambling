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
    private static final Set<String> HOSTS = new HashSet<>(), KEYWORDS = new HashSet<>();
    private static long lastRefresh = 0;

    @Override
    public void handleLoadPackage(LoadPackageParam lpparam) {
        XposedBridge.log("AntiGambling 启动注入: " + lpparam.packageName);

        // 1. Hook loadUrl 拦截新网址
        try {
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
                    if (url != null && url.startsWith("http")) {
                        checkContent(wv, url); // 加载完成后偷偷检查源码内容
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("AntiGambling Hook loadUrl 失败: " + t.getMessage());
        }

        // 2. 拦截网页内跳转 (旧版 API，带防崩溃)
        try {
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
        } catch (Throwable ignored) {}

        // 3. 拦截网页内跳转 (新版 API，新版安卓全靠它)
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
    private boolean checkUrl(Context ctx, String url) {
    if (url == null || !url.startsWith("http")) return false;
    refreshData(ctx);
    String lower = url.toLowerCase(Locale.ROOT);
    
    for (String host : HOSTS) {
        if (lower.contains(host)) return true;
    }
    if (lower.contains("entry/register") || lower.contains("i_code=")) return true;
    for (String kw : KEYWORDS) {
        if (lower.contains(kw.toLowerCase(Locale.ROOT))) return true;
    }
    return false;
}

// 读取网页，进行“透视”检测 (防图片化、防隐藏)
private void checkContent(WebView wv, String url) {
    wv.postDelayed(() -> {
        try {
            // 抓取标题、正文、图片链接(src)和描述(alt)，以及隐藏的源码(innerHTML)
            String js = "(function(){" +
                    "try {" +
                    "var text = (document.title||'') + ' ' + (document.body?document.body.innerText:'');" +
                    "var imgs = document.querySelectorAll('img');" +
                    "for(var i=0; i<imgs.length; i++){ text += ' ' + (imgs[i].src||'') + ' ' + (imgs[i].alt||''); }" +
                    "var html = document.body ? document.body.innerHTML : '';" +
                    "return text + ' ' + html;" +
                    "} catch(e) { return ''; }" +
                    "})()";

            wv.evaluateJavascript(js, value -> {
                if (value == null) return;
                String text = value.toLowerCase(Locale.ROOT);
                
                // 内置强力特征词
                String[] deadlyWords = {"博彩", "赌博", "百家乐", "拉斯维加斯", "注册送彩金", "首存", "老虎机", "棋牌", "娱乐城", "bocai", "dubo", "baijiale"};
                for (String word : deadlyWords) {
                    if (text.contains(word)) {
                        XposedBridge.log("AntiGambling 源码/图片命中特征词: " + word);
                        showWarning(wv, url);
                        return;
                    }
                }
                
                // 匹配 App 里的动态关键词
                for (String kw : KEYWORDS) {
                    if (text.contains(kw.toLowerCase(Locale.ROOT))) {
                        XposedBridge.log("AntiGambling 源码/图片命中动态词: " + kw);
                        showWarning(wv, url);
                        break;
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("AntiGambling 网页内容检测异常: " + t.getMessage());
        }
    }, 3000);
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
                glassBg.setColor(Color.parseColor("#E61E1E1E")); // 90%深色透明背景
                glassBg.setCornerRadius(60f); // 大圆角
                glassBg.setStroke(3, Color.parseColor("#33FFFFFF")); // 细白边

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
                msg.setText("检测到疑似赌博网站：\n\n" + url + "\n\n请立刻停止访问，保护财产安全！");
                msg.setTextColor(Color.parseColor("#B0B0B0"));
                msg.setTextSize(16f);
                msg.setPadding(0, 40, 0, 60);
                layout.addView(msg);

                TextView btn = new TextView(ctx);
                GradientDrawable btnBg = new GradientDrawable();
                btnBg.setColor(Color.parseColor("#CCFFFFFF")); // 80%白色磨砂底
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
                        window.setBackgroundBlurRadius(80); // 毛玻璃模糊度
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
