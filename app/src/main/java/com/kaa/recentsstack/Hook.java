package com.kaa.recentsstack;

import android.view.ViewGroup;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class Hook implements IXposedHookLoadPackage {

    static final String TARGET_PKG = "com.transsion.XOSLauncher"; // cek ulang
    // GANTI dengan hasil jadx:
    static final String RECENTS_CLASS = "TODO.RecentsView";
    static final String LAYOUT_METHOD = "updatePageOffsets";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!TARGET_PKG.equals(lpparam.packageName)) return;

        Class<?> cls = XposedHelpers.findClassIfExists(RECENTS_CLASS, lpparam.classLoader);
        if (cls == null) {
            XposedBridge.log("KaaStack: class " + RECENTS_CLASS + " tidak ketemu");
            return;
        }

        XposedHelpers.findAndHookMethod(cls, LAYOUT_METHOD, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    StackLayout.apply((ViewGroup) param.thisObject);
                } catch (Throwable t) {
                    XposedBridge.log("KaaStack error: " + t);
                }
            }
        });
        XposedBridge.log("KaaStack: hook aktif di " + RECENTS_CLASS);
    }
}
