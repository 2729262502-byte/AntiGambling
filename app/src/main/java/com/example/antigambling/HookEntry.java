package com.example.antigambling;

import android.app.AlertDialog;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import java.util.*;
import java.util.regex.Pattern;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class HookEntry implements IXposedHookLoadPackage {
    private static final Set<String> HOSTS = new HashSet<>(), KEYWORDS = new HashSet<>();
    private static final List<String[]> SEVERE = new ArrayList<>(), GENTLE = new ArrayList<>();
    private static final Pattern[] PATTERNS = new Pattern[]{
        Pattern.compile("(?i)/(casino|bet|gambling|poker|slots?)(/|\\?|$)"), Pattern.compile("(博彩|赌博|赌场|下注|押注)")
    };
    private static long lastRefresh = 0;
    private static final Set<WebView> warned = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Random RANDOM = new Random();

    @Override
    public void handleLoadPackage(LoadPackageParam lpparam) {
        XposedHelpers.findAndHookMethod(WebView.class, "loadUrl", String.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) {
                String url = (String) param.args[0]; WebView wv = (WebView) param.thisObject;
                if (url == null || wv == null) return;
                int hit = checkUrl(wv.getContext(), url);
                if (hit != 0) { param.setResult(null); showWarning(wv, url, hit); }
            }
            @Override protected void afterHookedMethod(MethodHookParam param) {
                String url = (String) param.args[0]; WebView wv = (WebView) param.thisObject;
                if (url != null && url.startsWith("http")) checkContent(wv, url);
            }
        });

        XposedHelpers.findAndHookMethod(WebView.class, "shouldOverrideUrlLoading", WebView.class, String.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) {
                String url = (String) param.args[1]; WebView wv = (WebView) param.thisObject;
                if (url == null || wv == null) return;
                int hit = checkUrl(wv.getContext(), url);
                if (hit != 0) { param.setResult(true); showWarning(wv, url, hit); }
            }
        });

        try {
            XposedHelpers.findAndHookMethod(WebView.class, "shouldOverrideUrlLoading", WebView.class, WebResourceRequest.class, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    WebResourceRequest req = (WebResourceRequest) param.args[1]; WebView wv = (WebView) param.thisObject;
                    if (req == null || wv == null) return;
                    String url = req.getUrl().toString();
                    int hit = checkUrl(wv.getContext(), url);
                    if (hit != 0) { param.setResult(true); showWarning(wv, url, hit); }
                }
            });
        } catch (Throwable ignored) {}
    }
    private int checkUrl(Context ctx, String url) {
    if (url == null || !url.startsWith("http")) return 0;
    String lower = url.toLowerCase(Locale.ROOT);
    refreshData(ctx);
    try {
        String host = java.net.URI.create(url.trim()).getHost();
        if (host != null) {
            host = host.toLowerCase(Locale.ROOT).replaceAll("^www\\.", "");
            if (HOSTS.contains(host)) return 1;
            for (String b : HOSTS) if (host.endsWith("." + b)) return 1;
        }
    } catch (Throwable ignored) {}
    for (Pattern p : PATTERNS) if (p.matcher(url).find()) return 2;
    for (String kw : KEYWORDS) if (lower.contains(kw.toLowerCase(Locale.ROOT))) return 2;
    return 0;
}

private void checkContent(WebView wv, String url) {
    wv.postDelayed(() -> {
        try {
            wv.evaluateJavascript("(function(){return (document.title||'')+' '+(document.body?document.body.innerText:'');})()", value -> {
                if (value == null) return;
                refreshData(wv.getContext());
                for (String kw : KEYWORDS) if (value.toLowerCase(Locale.ROOT).contains(kw.toLowerCase(Locale.ROOT))) {
                    showWarning(wv, url, 2); break;
                }
            });
        } catch (Throwable ignored) {}
    }, 2500);
}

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
    try {
        Cursor c = ctx.getContentResolver().query(Uri.parse("content://com.example.antigambling.provider/dialogs"), null, null, null, null);
        if (c != null) {
            List<String[]> sev = new ArrayList<>(), gen = new ArrayList<>();
            while (c.moveToNext()) {
                String[] row = {c.getString(0), c.getString(1), c.getString(2)};
                if (c.getInt(3) == 1) gen.add(row); else sev.add(row);
            }
            c.close();
            synchronized (SEVERE) { SEVERE.clear(); SEVERE.addAll(sev); }
            synchronized (GENTLE) { GENTLE.clear(); GENTLE.addAll(gen); }
        }
    } catch (Throwable ignored) {}
            }
        private void showWarning(WebView wv, String url, int hit) {
        Context ctx = wv.getContext();
        if (ctx == null || !warned.add(wv)) return;
        refreshData(ctx);
        String[] cfg;
        if (hit == 1) {
            synchronized (SEVERE) { cfg = SEVERE.isEmpty() ? new String[]{BlacklistStore.SEVERE_TITLE, BlacklistStore.SEVERE_MESSAGE, BlacklistStore.SEVERE_BUTTON} : SEVERE.get(RANDOM.nextInt(SEVERE.size())); }
        } else {
            synchronized (GENTLE) { cfg = GENTLE.isEmpty() ? new String[]{BlacklistStore.GENTLE_TITLE, BlacklistStore.GENTLE_MESSAGE, BlacklistStore.GENTLE_BUTTON} : GENTLE.get(RANDOM.nextInt(GENTLE.size())); }
        }
        final String title = cfg[0], msg = cfg[1].replace("{url}", url), btn = cfg[2];
        
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                new AlertDialog.Builder(ctx).setTitle(title).setMessage(msg).setPositiveButton(btn, (d, w) -> {
                    warned.remove(wv); wv.post(() -> { wv.stopLoading(); if (wv.canGoBack()) wv.goBack(); else wv.loadUrl("about:blank"); });
                }).setCancelable(false).show();
            } catch (Exception e) { warned.remove(wv); }
        });
    }
}
