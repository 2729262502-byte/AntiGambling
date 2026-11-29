package com.example.antigambling;

import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class HookEntry implements IXposedHookLoadPackage {
    @Override
    public void handleLoadPackage(LoadPackageParam lpparam) {
        // 只要软件一打开（Activity.onCreate），就强制弹窗
        XposedHelpers.findAndHookMethod("android.app.Activity", lpparam.classLoader, "onCreate", android.os.Bundle.class, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                final android.app.Activity activity = (android.app.Activity) param.thisObject;
                new Handler(Looper.getMainLooper()).post(() -> {
                    try {
                        new AlertDialog.Builder(activity)
                            .setTitle("注入成功测试")
                            .setMessage("LSPosed 成功注入到了:\n" + lpparam.packageName)
                            .setPositiveButton("好", null)
                            .show();
                    } catch (Exception e) {}
                });
            }
        });
    }
}
