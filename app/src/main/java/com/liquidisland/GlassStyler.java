package com.liquidisland;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

final class GlassStyler {
    private static final int TAG_DONE = 0x4c490001;
    private static int lastMode = -1;

    static void apply(final View root) {
        if (root.getTag(TAG_DONE) != null) return;
        root.setTag(TAG_DONE, Boolean.TRUE);

        final Context ctx = root.getContext();
        final float dp = root.getResources().getDisplayMetrics().density;
        final RemoteConfig rc = RemoteConfig.get(ctx);
        final Drawable orig = root.getBackground();
        final LiquidGlassDrawable glass = new LiquidGlassDrawable(dp, rc);
        final BarsDrawable bars = new BarsDrawable(dp, rc);
        root.getOverlay().add(bars);

        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l, h = b - t;
            int pad = (int) (16 * dp), bw = (int) (46 * dp);
            bars.setBounds(w - pad - bw, (int) (h * 0.24f), w - pad, (int) (h * 0.76f));
        });

        final Runnable refresh = () -> {
            boolean en = rc.b("enabled", true);
            int mode = rc.i("colorMode", 0);
            ColorState.applyConfig(mode == 1, rc.i("custom", Config.ACCENT));
            if (mode != lastMode) { lastMode = mode; AudioLevels.get(ctx).invalidateTrack(); }
            AudioLevels.get(ctx).kick();
            root.setBackground(en ? glass : orig);
            if (en) clearOpaqueChildBackgrounds(root, 0);
            setBlur(root, en ? rc.i("blur", Config.BLUR_RADIUS_PX) : 0);
            glass.invalidateSelf();
            bars.invalidateSelf();
        };

        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                AudioLevels.get(ctx).register(bars);
                if (!rc.listeners.contains(refresh)) rc.listeners.add(refresh);
            }
            @Override public void onViewDetachedFromWindow(View v) {
                AudioLevels.get(ctx).unregister(bars);
                rc.listeners.remove(refresh);
            }
        });
        AudioLevels.get(ctx).register(bars);
        rc.listeners.add(refresh);
        refresh.run();
    }

    private static void setBlur(View root, int radius) {
        try {
            ViewGroup.LayoutParams p = root.getLayoutParams();
            if (!(p instanceof WindowManager.LayoutParams)) return;
            WindowManager.LayoutParams w = (WindowManager.LayoutParams) p;
            if (radius > 0) {
                w.format = PixelFormat.TRANSLUCENT;
                w.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
            } else {
                w.flags &= ~WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
            }
            w.setBlurBehindRadius(radius);
            if (root.isAttachedToWindow())
                root.getContext().getSystemService(WindowManager.class).updateViewLayout(root, w);
        } catch (Throwable ignored) { }
    }

    /** Remove big opaque backgrounds that would hide the glass (only on children ~as wide as the root). */
    private static void clearOpaqueChildBackgrounds(View v, int depth) {
        if (!(v instanceof ViewGroup) || depth > 2) return;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            Drawable bg = c.getBackground();
            boolean big = g.getWidth() == 0 || c.getWidth() >= g.getWidth() * 0.9f;
            if (big && (bg instanceof ColorDrawable || bg instanceof GradientDrawable)) c.setBackground(null);
            clearOpaqueChildBackgrounds(c, depth + 1);
        }
    }
}
