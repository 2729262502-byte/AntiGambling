package com.example.antigambling;

import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class HookEntry implements IXposedHookLoadPackage {
    @Override
    public void handleLoadPackage(LoadPackageParam lpparam) {
        XposedBridge.log("AntiGambling 追踪器启动: " + lpparam.packageName);

        // 追踪点 1：只要这个 App 创建了 WebView 组件，立刻打印
        try {
            XposedHelpers.findAndHookMethod(WebView.class, "getUrl", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    String url = (String) param.getResult();
                    if (url != null && url.startsWith("http")) {
                        XposedBridge.log("AntiGambling WebView正在访问: " + url);
                    }
                }
            });
        } catch (Throwable t) {}

        // 追踪点 2：抓取所有加载网页的动作
        XposedHelpers.findAndHookMethod(WebView.class, "loadUrl", String.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                XposedBridge.log("AntiGambling 拦截到 loadUrl: " + param.args[0]);
            }
        });
    }
}
