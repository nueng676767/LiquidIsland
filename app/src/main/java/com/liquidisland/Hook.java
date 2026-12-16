package com.liquidisland;

import android.content.Context;
import android.graphics.PixelFormat;
import android.view.View;
import android.view.WindowManager;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class Hook implements IXposedHookLoadPackage {
    static final String TAG = "LiquidIsland";
    private static String lastRe;
    private static Pattern lastPat;
    private static boolean pinged;
    private static final Set<String> seen = new HashSet<>();

    private static synchronized boolean matches(RemoteConfig rc, String title, String cls) {
        String re = rc.s("match", Config.MATCH);
        if (!re.equals(lastRe)) {
            lastRe = re;
            try { lastPat = Pattern.compile(re); } catch (Throwable t) { lastPat = Pattern.compile(Config.MATCH); }
        }
        return lastPat.matcher(title).find() || lastPat.matcher(cls).find();
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (lp.packageName.equals("com.liquidisland")) {
            try {
                XposedHelpers.findAndHookMethod("com.liquidisland.ModuleStatus", lp.classLoader, "isActive",
                        XC_MethodReplacement.returnConstant(true));
            } catch (Throwable t) { XposedBridge.log(TAG + ": status " + t); }
            return;
        }
        try {
            Class<?> wmg = XposedHelpers.findClass("android.view.WindowManagerGlobal", lp.classLoader);
            XposedBridge.hookAllMethods(wmg, "addView", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        View v = (View) p.args[0];
                        if (!(p.args[1] instanceof WindowManager.LayoutParams)) return;
                        WindowManager.LayoutParams wlp = (WindowManager.LayoutParams) p.args[1];
                        Context ctx = v.getContext();
                        RemoteConfig rc = RemoteConfig.get(ctx);
                        String title = String.valueOf(wlp.getTitle()).replace('\n', ' ').replace('\t', ' ');
                        String cls = v.getClass().getName();
                        if (!pinged) { pinged = true; rc.ping("hooked", ctx.getPackageName()); }
                        if (seen.add(title + "\t" + cls)) rc.ping("seen", title + "\t" + cls);
                        if (!rc.b("enabled", true) || !matches(rc, title, cls)) return;
                        int blur = rc.i("blur", Config.BLUR_RADIUS_PX);
                        if (blur > 0) {
                            wlp.format = PixelFormat.TRANSLUCENT;
                            wlp.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                            wlp.setBlurBehindRadius(blur);
                        }
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + ": before " + t);
                    }
                }

                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        View v = (View) p.args[0];
                        if (!(p.args[1] instanceof WindowManager.LayoutParams)) return;
                        WindowManager.LayoutParams wlp = (WindowManager.LayoutParams) p.args[1];
                        RemoteConfig rc = RemoteConfig.get(v.getContext());
                        String title = String.valueOf(wlp.getTitle()).replace('\n', ' ').replace('\t', ' ');
                        if (!matches(rc, title, v.getClass().getName())) return;
                        rc.ping("matched", title);
                        GlassStyler.apply(v);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + ": after " + t);
                    }
                }
            });
            XposedBridge.log(TAG + ": hooked " + lp.packageName);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": init " + t);
        }
    }
}
