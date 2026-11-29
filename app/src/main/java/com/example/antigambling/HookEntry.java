package com.example.antigambling;

import android.app.Dialog;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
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
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class HookEntry implements IXposedHookLoadPackage {

    // 戒赌卫士自身包名
    private static final String SELF_PACKAGE =
            "com.example.antigambling";

    // 黑名单域名缓存
    private static volatile Set<String> HOSTS =
            Collections.emptySet();

    // 风险关键词缓存
    private static volatile Set<String> KEYWORDS =
            Collections.emptySet();

    // 后台数据刷新线程
    private static final ExecutorService DATA_EXECUTOR =
            Executors.newSingleThreadExecutor();

    // 主线程 Handler
    private static final Handler MAIN_HANDLER =
            new Handler(Looper.getMainLooper());

    // 防止重复刷新
    private static final AtomicBoolean REFRESHING =
            new AtomicBoolean(false);

    // 最近一次刷新时间
    private static volatile long lastRefresh = 0;

    // 弹窗防重复记录
    private static final Map<WebView, String> WARNING_MAP =
            Collections.synchronizedMap(new WeakHashMap<>());

    // 防止同一网址重复警告
    private static final Set<String> WARNED_URLS =
            ConcurrentHashMap.newKeySet();

    // 英文和中文内置风险关键词
    private static final String[] DEFAULT_KEYWORDS = {
            "博彩",
            "赌博",
            "百家乐",
            "老虎机",
            "娱乐城",
            "体育投注",
            "在线赌场",
            "注册送",
            "送彩金",
            "投注",
            "casino",
            "gambling",
            "sportsbook",
            "betting",
            "jackpot",
            "slot machine",
            "online casino",
            "poker betting"
    };

    @Override
    public void handleLoadPackage(LoadPackageParam lpparam) {

        // 排除戒赌卫士自身
        if (SELF_PACKAGE.equals(lpparam.packageName)) {
            return;
        }

        XposedBridge.log(
                "AntiGambling：已注入进程 " +
                lpparam.packageName
        );

        // 注册 WebView 拦截
        hookWebViewLoadUrl();

        // 注册网页跳转拦截
        hookWebViewClient();

        XposedBridge.log(
                "AntiGambling：防护 Hook 注册完成"
        );
    }
        // 已经 Hook 的 WebViewClient 类
    private static final Set<Class<?>> HOOKED_CLIENTS =
            ConcurrentHashMap.newKeySet();

    // ==============================
    // 一、Hook WebView 加载方法
    // ==============================

    private void hookWebViewLoadUrl() {

        // 普通 loadUrl(String)
        try {
            XposedHelpers.findAndHookMethod(
                    WebView.class,
                    "loadUrl",
                    String.class,
                    new XC_MethodHook() {

                        @Override
                        protected void beforeHookedMethod(
                                MethodHookParam param) {

                            WebView wv = (WebView) param.thisObject;
                            String url = (String) param.args[0];

                            if (checkUrl(wv.getContext(), url)) {

                                param.setResult(null);

                                wv.stopLoading();

                                showWarning(wv, url);
                            }
                        }
                    }
            );

        } catch (Throwable t) {
            XposedBridge.log(
                    "AntiGambling：loadUrl Hook 失败：" + t
            );
        }

        // loadUrl(String, Map)
        try {
            XposedHelpers.findAndHookMethod(
                    WebView.class,
                    "loadUrl",
                    String.class,
                    Map.class,
                    new XC_MethodHook() {

                        @Override
                        protected void beforeHookedMethod(
                                MethodHookParam param) {

                            WebView wv = (WebView) param.thisObject;
                            String url = (String) param.args[0];

                            if (checkUrl(wv.getContext(), url)) {

                                param.setResult(null);

                                wv.stopLoading();

                                showWarning(wv, url);
                            }
                        }
                    }
            );

        } catch (Throwable t) {
            XposedBridge.log(
                    "AntiGambling：带请求头 loadUrl Hook 失败：" + t
            );
        }

        // postUrl(String, byte[])
        try {
            XposedHelpers.findAndHookMethod(
                    WebView.class,
                    "postUrl",
                    String.class,
                    byte[].class,
                    new XC_MethodHook() {

                        @Override
                        protected void beforeHookedMethod(
                                MethodHookParam param) {

                            WebView wv = (WebView) param.thisObject;
                            String url = (String) param.args[0];

                            if (checkUrl(wv.getContext(), url)) {

                                param.setResult(null);

                                wv.stopLoading();

                                showWarning(wv, url);
                            }
                        }
                    }
            );

        } catch (Throwable t) {
            XposedBridge.log(
                    "AntiGambling：postUrl Hook 失败：" + t
            );
        }

        XposedBridge.log(
                "AntiGambling：WebView 加载方法 Hook 完成"
        );
    }


    // ==============================
    // 二、Hook WebViewClient
    // ==============================

    private void hookWebViewClient() {

        try {

            XposedHelpers.findAndHookMethod(
                    WebView.class,
                    "setWebViewClient",
                    WebViewClient.class,
                    new XC_MethodHook() {

                        @Override
                        protected void afterHookedMethod(
                                MethodHookParam param) {

                            try {

                                WebViewClient client =
                                        (WebViewClient) param.args[0];

                                if (client == null) {
                                    return;
                                }

                                hookClientHierarchy(
                                        client.getClass()
                                );

                            } catch (Throwable t) {

                                XposedBridge.log(
                                        "AntiGambling：Client 注册失败：" + t
                                );
                            }
                        }
                    }
            );

        } catch (Throwable t) {

            XposedBridge.log(
                    "AntiGambling：setWebViewClient Hook 失败：" + t
            );
        }
    }


    // ==============================
    // 三、Hook WebViewClient 子类
    // ==============================

    private void hookClientHierarchy(Class<?> clazz) {

                Class<?> current = clazz;

        while (current != null &&
                WebViewClient.class.isAssignableFrom(current)) {

            if (HOOKED_CLIENTS.add(current)) {

                hookOverrideMethod(current);

                hookPageFinishedMethod(current);
            }

            if (current == WebViewClient.class) {
                break;
            }

            current = current.getSuperclass();
        }
    }


    // ==============================
    // 四、拦截网页内部跳转
    // ==============================

    private void hookOverrideMethod(Class<?> clazz) {

        try {

            XposedBridge.hookAllMethods(
                    clazz,
                    "shouldOverrideUrlLoading",
                    new XC_MethodHook() {

                        @Override
                        protected void beforeHookedMethod(
                                MethodHookParam param) {

                            try {

                                if (param.args == null ||
                                        param.args.length < 2) {
                                    return;
                                }

                                if (!(param.args[0] instanceof WebView)) {
                                    return;
                                }

                                WebView wv =
                                        (WebView) param.args[0];

                                String url = null;

                                if (param.args[1] instanceof String) {

                                    url = (String) param.args[1];

                                } else if (param.args[1]
                                        instanceof WebResourceRequest) {

                                    WebResourceRequest request =
                                            (WebResourceRequest) param.args[1];

                                    if (request.getUrl() != null) {
                                        url = request.getUrl().toString();
                                    }
                                }

                                if (url != null &&
                                        checkUrl(wv.getContext(), url)) {

                                    param.setResult(true);

                                    wv.stopLoading();

                                    showWarning(wv, url);

                                    XposedBridge.log(
                                            "AntiGambling：拦截跳转：" + url
                                    );
                                }

                            } catch (Throwable t) {

                                XposedBridge.log(
                                        "AntiGambling：跳转检测异常：" + t
                                );
                            }
                        }
                    }
            );

        } catch (Throwable t) {

            XposedBridge.log(
                    "AntiGambling：跳转 Hook 失败：" + t
            );
        }
    }


    // ==============================
    // 五、监听页面加载完成
    // ==============================

    private void hookPageFinishedMethod(Class<?> clazz) {

        try {

            XposedBridge.hookAllMethods(
                    clazz,
                    "onPageFinished",
                    new XC_MethodHook() {

                        @Override
                        protected void afterHookedMethod(
                                MethodHookParam param) {

                            try {

                                if (param.args == null ||
                                        param.args.length < 2) {
                                    return;
                                }

                                if (!(param.args[0] instanceof WebView)) {
                                    return;
                                }

                                if (!(param.args[1] instanceof String)) {
                                    return;
                                }

                                WebView wv =
                                        (WebView) param.args[0];

                                String url =
                                        (String) param.args[1];

                                if (url != null &&
                                        url.startsWith("http")) {

                                    checkContent(wv, url);
                                }

                            } catch (Throwable t) {

                                XposedBridge.log(
                                        "AntiGambling：页面检测异常：" + t
                                );
                            }
                        }
                    }
            );

        } catch (Throwable t) {

            XposedBridge.log(
                    "AntiGambling：页面完成 Hook 失败：" + t
            );
        }
    }
        // ==============================
    // 六、网址风险检测
    // ==============================

    private boolean checkUrl(Context ctx, String url) {

        if (url == null || url.length() == 0) {
            return false;
        }

        try {

            Uri uri = Uri.parse(url);

            String scheme = uri.getScheme();

            // 只检测 HTTP 和 HTTPS
            if (scheme == null ||
                    !(scheme.equalsIgnoreCase("http") ||
                      scheme.equalsIgnoreCase("https"))) {
                return false;
            }

            String host = uri.getHost();

            if (host == null || host.length() == 0) {
                return false;
            }

            host = normalizeHost(host);

            // 刷新黑名单缓存
            if (ctx != null) {
                refreshData(ctx);
            }

            // 精准域名匹配
            for (String blockedHost : HOSTS) {

                if (host.equals(blockedHost) ||
                        host.endsWith("." + blockedHost)) {

                    XposedBridge.log(
                            "AntiGambling：命中黑名单域名：" + host
                    );

                    return true;
                }
            }

            // URL 关键词匹配
            String lowerUrl = url.toLowerCase(Locale.ROOT);

            for (String keyword : DEFAULT_KEYWORDS) {

                if (lowerUrl.contains(
                        keyword.toLowerCase(Locale.ROOT))) {

                    return true;
                }
            }

            for (String keyword : KEYWORDS) {

                if (keyword != null &&
                        !keyword.trim().isEmpty() &&
                        lowerUrl.contains(
                                keyword.toLowerCase(Locale.ROOT))) {

                    return true;
                }
            }

        } catch (Throwable t) {

            XposedBridge.log(
                    "AntiGambling：网址检测异常：" + t
            );
        }

        return false;
    }


    // ==============================
    // 七、域名标准化
    // ==============================

    private String normalizeHost(String host) {

        if (host == null) {
            return "";
        }

        host = host.trim().toLowerCase(Locale.ROOT);

        // 删除域名末尾的点
        while (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }

        return host;
    }


    // ==============================
    // 八、异步刷新黑名单
    // ==============================

    private static void refreshData(Context ctx) {

        if (ctx == null) {
            return;
        }

        long now = System.currentTimeMillis();

        // 60 秒刷新一次
        if (now - lastRefresh < 60000) {
            return;
        }

        // 防止多个线程重复刷新
        if (!REFRESHING.compareAndSet(false, true)) {
            return;
        }

        final Context appContext =
                ctx.getApplicationContext();

        DATA_EXECUTOR.execute(() -> {

            Set<String> newHosts = new HashSet<>();
            Set<String> newKeywords = new HashSet<>();

            try {

                // 默认关键词
                for (String keyword : DEFAULT_KEYWORDS) {
                    newKeywords.add(
                            keyword.toLowerCase(Locale.ROOT)
                    );
                }

                // 读取域名黑名单
                Cursor hostCursor = null;

                try {

                    hostCursor = appContext.getContentResolver().query(
                            Uri.parse(
                                    "content://com.example.antigambling.provider/hosts"
                            ),
                            null,
                            null,
                            null,
                            null
                    );

                    if (hostCursor != null) {

                        while (hostCursor.moveToNext()) {

                            String host = hostCursor.getString(0);

                            if (host != null &&
                                    !host.trim().isEmpty()) {

                                newHosts.add(
                                        host.toLowerCase(Locale.ROOT).trim()
                                );
                            }
                        }
                    }

                } finally {

                    if (hostCursor != null) {
                        hostCursor.close();
                    }
                }


                // 读取关键词黑名单
                Cursor keywordCursor = null;

                try {

                    keywordCursor = appContext.getContentResolver().query(
                            Uri.parse(
                                    "content://com.example.antigambling.provider/keywords"
                            ),
                            null,
                            null,
                            null,
                            null
                    );

                         if (keywordCursor != null) {

                        while (keywordCursor.moveToNext()) {

                            String keyword =
                                    keywordCursor.getString(0);

                            if (keyword != null &&
                                    !keyword.trim().isEmpty()) {

                                newKeywords.add(
                                        keyword.toLowerCase(Locale.ROOT).trim()
                                );
                            }
                        }
                    }

                } finally {

                    if (keywordCursor != null) {
                        keywordCursor.close();
                    }
                }


                // 整体替换缓存，避免并发修改
                HOSTS = Collections.unmodifiableSet(
                        newHosts
                );

                KEYWORDS = Collections.unmodifiableSet(
                        newKeywords
                );

                lastRefresh = System.currentTimeMillis();

                XposedBridge.log(
                        "AntiGambling：黑名单更新完成，域名数量：" +
                        newHosts.size() +
                        "，关键词数量：" +
                        newKeywords.size()
                );

            } catch (Throwable t) {

                XposedBridge.log(
                        "AntiGambling：黑名单刷新失败：" + t
                );

            } finally {

                REFRESHING.set(false);
            }
        });
    }
        // ==============================
    // 九、网页正文检测
    // ==============================

    private void checkContent(WebView wv, String url) {

        if (wv == null || url == null) {
            return;
        }

        // 先检查当前网址
        if (checkUrl(wv.getContext(), url)) {
            blockRiskPage(wv, url);
            return;
        }

        wv.postDelayed(() -> {

            try {

                // 防止检测旧页面
                if (wv.getUrl() == null ||
                        !wv.getUrl().equals(url)) {
                    return;
                }

                String js =
                        "(function() {" +
                        "try {" +
                        "return JSON.stringify({" +
                        "title: document.title || ''," +
                        "body: document.body ? document.body.innerText : ''" +
                        "});" +
                        "} catch(e) { return ''; }" +
                        "})()";

                wv.evaluateJavascript(js, value -> {

                    try {

                        if (value == null ||
                                value.equals("null")) {
                            return;
                        }

                        // 解析 JavaScript 返回的 JSON 字符串
                        String text = decodeJsString(value);

                        if (text == null ||
                                text.isEmpty()) {
                            return;
                        }

                        text = text.toLowerCase(Locale.ROOT);

                        if (containsRiskKeyword(text)) {

                            XposedBridge.log(
                                    "AntiGambling：网页正文命中风险关键词：" +
                                    url
                            );

                            blockRiskPage(wv, url);
                        }

                    } catch (Throwable t) {

                        XposedBridge.log(
                                "AntiGambling：正文解析失败：" + t
                        );
                    }
                });

            } catch (Throwable t) {

                XposedBridge.log(
                        "AntiGambling：正文检测失败：" + t
                );
            }

        }, 1500);
    }


    // ==============================
    // 十、JavaScript 字符串解码
    // ==============================

    private String decodeJsString(String value) {

        if (value == null) {
            return "";
        }

        try {

            // evaluateJavascript 返回 JSON 编码字符串
            if (Build.VERSION.SDK_INT >= 19) {

                return new org.json.JSONTokener(value)
                        .nextValue()
                        .toString();
            }

        } catch (Throwable t) {

            XposedBridge.log(
                    "AntiGambling：JSON 解码失败：" + t
            );
        }

        return value;
    }


    // ==============================
    // 十一、关键词检测
    // ==============================

    private boolean containsRiskKeyword(String text) {

        if (text == null || text.isEmpty()) {
            return false;
        }

        for (String keyword : KEYWORDS) {

            if (keyword != null &&
                    !keyword.isEmpty() &&
                    text.contains(
                            keyword.toLowerCase(Locale.ROOT))) {

                return true;
            }
        }

        for (String keyword : DEFAULT_KEYWORDS) {

            if (text.contains(
                    keyword.toLowerCase(Locale.ROOT))) {

                return true;
            }
        }

        return false;
    }


    // ==============================
    // 十二、风险页面阻断
    // ==============================

    private void blockRiskPage(WebView wv, String url) {

        if (wv == null) {
            return;
        }

        MAIN_HANDLER.post(() -> {

            try {

                // 防止重复处理同一个页面
                String previous = WARNING_MAP.get(wv);

                if (url.equals(previous)) {
                    return;
                }

                WARNING_MAP.put(wv, url);

                // 立即停止加载
                wv.stopLoading();

                // 清空风险页面
                wv.loadUrl("about:blank");

                // 显示警告
                showWarning(wv, url);

                XposedBridge.log(
                        "AntiGambling：风险页面已阻断：" + url
                );

            } catch (Throwable t) {

                XposedBridge.log(
                        "AntiGambling：风险阻断失败：" + t
                );
            }
        });
    }


    // ==============================
    // 十三、重置页面警告状态
    // ==============================

    private void resetWarning(WebView wv) {

        if (wv == null) {
            return;
        }

        WARNING_MAP.remove(wv);
    }
        // ==============================
    // 十四、风险警告弹窗
    // ==============================

    private void showWarning(WebView wv, String url) {

        if (wv == null) {
            return;
        }

        Context ctx = wv.getContext();

        if (ctx == null) {
            return;
        }

        MAIN_HANDLER.post(() -> {

            try {

                // 防止重复弹窗
                String previous = WARNING_MAP.get(wv);

                if (previous != null &&
                        previous.equals(url)) {
                    return;
                }

                WARNING_MAP.put(wv, url);

                Dialog dialog = new Dialog(ctx);

                dialog.requestWindowFeature(
                        Window.FEATURE_NO_TITLE
                );

                // 磨砂玻璃背景
                GradientDrawable glassBg =
                        new GradientDrawable();

                glassBg.setColor(
                        Color.parseColor("#E61E1E1E")
                );

                glassBg.setCornerRadius(dp(ctx, 24));

                glassBg.setStroke(
                        dp(ctx, 1),
                        Color.parseColor("#55FFFFFF")
                );

                LinearLayout layout =
                        new LinearLayout(ctx);

                layout.setOrientation(
                        LinearLayout.VERTICAL
                );

                layout.setBackground(glassBg);

                layout.setPadding(
                        dp(ctx, 24),
                        dp(ctx, 26),
                        dp(ctx, 24),
                        dp(ctx, 22)
                );

                // 标题
                TextView title = new TextView(ctx);

                title.setText("⚠️ 高危风险提醒");

                title.setTextColor(Color.WHITE);

                title.setTextSize(22);

                title.setTypeface(
                        null,
                        Typeface.BOLD
                );

                title.setGravity(Gravity.CENTER);

                layout.addView(title);

                // 提醒内容
                TextView msg = new TextView(ctx);

                msg.setText(
                        "戒赌卫士检测到高风险赌博网站：\n\n"
                                + url
                                + "\n\n为了保护你的财产安全，"
                                + "系统已经阻止本次访问。"
                );

                msg.setTextColor(
                        Color.parseColor("#DDDDDD")
                );

                msg.setTextSize(15);

                msg.setGravity(Gravity.CENTER);

                msg.setPadding(
                        0,
                        dp(ctx, 24),
                        0,
                        dp(ctx, 28)
                );

                layout.addView(msg);

                // 确认按钮
                TextView btn = new TextView(ctx);

                GradientDrawable btnBg =
                        new GradientDrawable();

                btnBg.setColor(
                        Color.parseColor("#CCFFFFFF")
                );

                btnBg.setCornerRadius(
                        dp(ctx, 16)
                );

                btn.setBackground(btnBg);

                btn.setText(
                        "我清醒了，立刻离开"
                );

                btn.setTextColor(Color.BLACK);

                btn.setTextSize(17);

                btn.setTypeface(
                        null,
                        Typeface.BOLD
                );

                btn.setGravity(Gravity.CENTER);

                btn.setPadding(
                        dp(ctx, 12),
                        dp(ctx, 15),
                        dp(ctx, 12),
                        dp(ctx, 15)
                );

                btn.setOnClickListener(v -> {

                    try {

                        dialog.dismiss();

                        wv.post(() -> {

                            try {

                                wv.stopLoading();

                                wv.loadUrl("about:blank");

                                resetWarning(wv);

                            } catch (Throwable t) {

                                XposedBridge.log(
                                        "AntiGambling：退出风险页面失败：" + t
                                );
                            }
                        });

                    } catch (Throwable t) {

                        XposedBridge.log(
                                "AntiGambling：按钮操作失败：" + t
                        );
                    }
                });

                layout.addView(
                        btn,
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                );

                dialog.setContentView(layout);

                dialog.setCancelable(false);

                                        dialog.setCancelable(false);

                dialog.setCanceledOnTouchOutside(false);

                Window window = dialog.getWindow();

                if (window != null) {

                    window.setBackgroundDrawable(
                            new ColorDrawable(Color.TRANSPARENT)
                    );

                    WindowManager.LayoutParams lp =
                            new WindowManager.LayoutParams();

                    lp.copyFrom(window.getAttributes());

                    int screenWidth =
                            ctx.getResources()
                                    .getDisplayMetrics()
                                    .widthPixels;

                    lp.width = Math.min(
                            (int) (screenWidth * 0.88f),
                            dp(ctx, 420)
                    );

                    lp.height =
                            WindowManager.LayoutParams.WRAP_CONTENT;

                    lp.gravity = Gravity.CENTER;

                    window.setAttributes(lp);

                    if (Build.VERSION.SDK_INT >=
                            Build.VERSION_CODES.S) {

                        try {

                            window.addFlags(
                                    WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                            );

                            window.setBackgroundBlurRadius(40);

                        } catch (Throwable ignored) {
                        }
                    }
                }

                dialog.show();

                // show 后再次设置窗口尺寸
                if (dialog.getWindow() != null) {

                    WindowManager.LayoutParams lp =
                            dialog.getWindow().getAttributes();

                    int screenWidth =
                            ctx.getResources()
                                    .getDisplayMetrics()
                                    .widthPixels;

                    lp.width = Math.min(
                            (int) (screenWidth * 0.88f),
                            dp(ctx, 420)
                    );

                    lp.height =
                            WindowManager.LayoutParams.WRAP_CONTENT;

                    dialog.getWindow().setAttributes(lp);
                }

            } catch (Throwable t) {

                XposedBridge.log(
                        "AntiGambling：弹窗显示失败：" + t
                );
            }
        });
    }


    // ==============================
    // 十五、dp 单位转换
    // ==============================

    private int dp(Context ctx, float value) {

        return (int) (
                value *
                        ctx.getResources()
                                .getDisplayMetrics()
                                .density
                        + 0.5f
        );
    }

}
