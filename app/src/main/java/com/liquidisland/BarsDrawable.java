package com.liquidisland;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Rounded bars in the current accent color; count, thickness and sensitivity are live settings. */
final class BarsDrawable extends Drawable {
    private final float dp;
    private final RemoteConfig rc;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rc2 = new RectF();
    private final float[] lv = new float[5];
    private float vis;

    BarsDrawable(float dp, RemoteConfig rc) {
        this.dp = dp;
        this.rc = rc;
        glow.setMaskFilter(new BlurMaskFilter(5f * dp, BlurMaskFilter.Blur.NORMAL));
    }

    void update(float[] levels, boolean playing) {
        System.arraycopy(levels, 0, lv, 0, 5);
        vis += ((playing ? 1f : 0f) - vis) * 0.14f;
        if (vis < 0.004f) vis = 0f;
        invalidateSelf();
    }

    @Override public void draw(Canvas c) {
        if (vis <= 0f || !rc.b("enabled", true) || !rc.b("bars", true)) return;
        Rect b = getBounds();
        if (b.isEmpty()) return;
        int n = Math.max(3, Math.min(9, rc.i("barCount", 5)));
        float bw = rc.i("barWidth", 34) / 10f * dp, gap = 3f * dp;
        float total = n * bw + (n - 1) * gap, startX = b.right - total;
        float sens = rc.i("sens", 100) / 100f;
        float minH = 4f * dp, maxH = b.height();
        p.setShader(new LinearGradient(0, b.top, 0, b.bottom, ColorState.light, ColorState.accent, Shader.TileMode.CLAMP));
        p.setAlpha((int) (255 * vis));
        glow.setColor(ColorState.accent);
        glow.setAlpha((int) (110 * vis));
        for (int i = 0; i < n; i++) {
            float pos = i * 4f / (n - 1);
            int lo = (int) pos, hi = Math.min(4, lo + 1);
            float fr = pos - lo;
            float level = Math.max(0f, Math.min(1f, (lv[lo] * (1 - fr) + lv[hi] * fr) * sens));
            float h = minH + (maxH - minH) * level;
            float x = startX + i * (bw + gap);
            rc2.set(x, b.centerY() - h / 2f, x + bw, b.centerY() + h / 2f);
            c.drawRoundRect(rc2, bw / 2f, bw / 2f, glow);
            c.drawRoundRect(rc2, bw / 2f, bw / 2f, p);
        }
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter f) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
