package com.kaa.recentsstack;

import android.view.ViewGroup;

import java.lang.reflect.Method;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class Hook implements IXposedHookLoadPackage {

    static final String TARGET_PKG    = "com.transsion.XOSLauncher";
    static final String MODULE_PKG    = "com.kaa.recentsstack";
    static final String RECENTS_CLASS = "com.android.quickstep.views.RecentsView";
    static final String[] LAYOUT_METHODS = {"updatePageOffsets", "computeScroll"};

    // saat kartu dihapus, tumpukan dijeda sebentar supaya tidak bertabrakan dengan animasi launcher
    static final String[] DISMISS_METHODS = {"dismiss"};
    static final long DISMISS_PAUSE_MS = 700;
    private static volatile long pauseUntil = 0L;

    private static XSharedPreferences prefs;
    private static StackLayout.Params cached;
    private static long lastRead;

    static synchronized StackLayout.Params params() {
        long now = System.currentTimeMillis();
        if (cached != null && now - lastRead < 500) return cached;
        if (prefs == null) prefs = new XSharedPreferences(MODULE_PKG, Config.PREFS);
        prefs.reload();
        cached = StackLayout.Params.from(prefs);
        lastRead = now;
        return cached;
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!TARGET_PKG.equals(lpparam.packageName)) return;

        final Class<?> cls = XposedHelpers.findClassIfExists(RECENTS_CLASS, lpparam.classLoader);
        if (cls == null) {
            XposedBridge.log("KaaStack: class " + RECENTS_CLASS + " tidak ketemu");
            return;
        }

        XC_MethodHook hook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (!cls.isInstance(param.thisObject)) return;
                    if (System.currentTimeMillis() < pauseUntil) return;
                    StackLayout.Params p = params();
                    if (!p.enabled) return;
                    StackLayout.apply((ViewGroup) param.thisObject, p);
                } catch (Throwable t) {
                    XposedBridge.log("KaaStack error: " + t);
                }
            }
        };

        for (String name : LAYOUT_METHODS) hookByName(cls, name, hook);

        XC_MethodHook dismissHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                pauseUntil = System.currentTimeMillis() + DISMISS_PAUSE_MS;
            }
        };
        for (String name : DISMISS_METHODS) hookByName(cls, name, dismissHook);
        XposedBridge.log("KaaStack: hook aktif di " + RECENTS_CLASS);
    }

    // pasang hook ke semua method bernama 'name' di class dan superclass-nya
    private static void hookByName(Class<?> cls, String name, XC_MethodHook hook) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name)) {
                    XposedBridge.hookMethod(m, hook);
                }
            }
        }
    }
}
