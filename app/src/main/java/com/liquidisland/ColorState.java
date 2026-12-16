package com.liquidisland;

import android.graphics.Bitmap;
import android.graphics.Color;

/** Current accent colors (smoothly follow the playing song's cover art). */
final class ColorState {
    static volatile int accent = Config.ACCENT, light = Config.ACCENT_LIGHT;
    private static int tAccent = Config.ACCENT, tLight = Config.ACCENT_LIGHT;

    static void setTarget(int a, int l) { tAccent = a; tLight = l; }
    static volatile boolean custom;
    private static int customColor = Config.ACCENT;

    static int lighten(int c) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        hsv[1] *= 0.45f; hsv[2] = 1f;
        return Color.HSVToColor(hsv);
    }

    /** Called whenever settings change. */
    static void applyConfig(boolean useCustom, int color) {
        boolean changed = useCustom != custom || (useCustom && color != customColor);
        custom = useCustom;
        customColor = color;
        if (changed) resetToDefault();
    }

    static void resetToDefault() {
        if (custom) { tAccent = customColor; tLight = lighten(customColor); }
        else { tAccent = Config.ACCENT; tLight = Config.ACCENT_LIGHT; }
    }

    /** @return true while still converging. */
    static boolean step() {
        accent = lerp(accent, tAccent, 0.07f);
        light = lerp(light, tLight, 0.07f);
        return accent != tAccent || light != tLight;
    }

    private static int lerp(int a, int b, float t) {
        if (a == b) return b;
        int out = 0xFF000000;
        for (int s = 16, i = 0; i < 3; i++, s -= 8) {
            int x = (a >> s) & 0xFF, y = (b >> s) & 0xFF;
            int d = y - x;
            int n = Math.abs(d) <= 1 ? y : x + Math.round(d * t);
            out |= n << s;
        }
        return out;
    }

    /** Dominant vivid color of the cover (hue-bucket weighted by saturation*value). */
    static void fromBitmap(Bitmap src) {
        if (custom) return;
        try {
            Bitmap b = src.getConfig() == Bitmap.Config.HARDWARE ? src.copy(Bitmap.Config.ARGB_8888, false) : src;
            b = Bitmap.createScaledBitmap(b, 48, 48, true);
            final int N = 24;
            float[] w = new float[N], r = new float[N], g = new float[N], bl = new float[N];
            float ar = 0, ag = 0, ab = 0; int cnt = 0;
            float[] hsv = new float[3];
            for (int y = 0; y < 48; y++) for (int x = 0; x < 48; x++) {
                int p = b.getPixel(x, y);
                int pr = Color.red(p), pg = Color.green(p), pb = Color.blue(p);
                ar += pr; ag += pg; ab += pb; cnt++;
                Color.RGBToHSV(pr, pg, pb, hsv);
                if (hsv[1] < 0.28f || hsv[2] < 0.22f) continue;
                int k = Math.min(N - 1, (int) (hsv[0] / 360f * N));
                float wt = hsv[1] * hsv[2];
                w[k] += wt; r[k] += pr * wt; g[k] += pg * wt; bl[k] += pb * wt;
            }
            int best = -1; float bw = 0;
            for (int k = 0; k < N; k++) if (w[k] > bw) { bw = w[k]; best = k; }
            int base;
            if (best >= 0 && bw > 1.5f) base = Color.rgb((int) (r[best] / w[best]), (int) (g[best] / w[best]), (int) (bl[best] / w[best]));
            else base = Color.rgb((int) (ar / cnt), (int) (ag / cnt), (int) (ab / cnt)); // grey/dark covers
            Color.colorToHSV(base, hsv);
            float hue = hsv[0], sat = hsv[1];
            int acc = Color.HSVToColor(new float[]{hue, Math.max(0.55f, Math.min(1f, sat * 1.15f)) * (sat < 0.15f ? 0f : 1f), 1f});
            int lit = Color.HSVToColor(new float[]{hue, sat < 0.15f ? 0f : 0.42f, 1f});
            setTarget(acc, lit);
        } catch (Throwable ignored) { }
    }
}
