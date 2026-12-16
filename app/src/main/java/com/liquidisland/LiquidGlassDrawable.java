package com.liquidisland;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/** Dark frosted pill + specular top highlight + rim light + accent caustic + moving sheen. All strengths are live settings. */
final class LiquidGlassDrawable extends Drawable {
    private final float dp;
    private final RemoteConfig rc;
    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spec = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint caustic = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();
    private final Matrix m = new Matrix();
    private Shader sheenShader, specShader;
    private int ver = -1, lastAccent;

    LiquidGlassDrawable(float dp, RemoteConfig rc) {
        this.dp = dp;
        this.rc = rc;
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(1.2f * dp);
    }

    private static int al(int a, float f) {
        return Math.max(0, Math.min(255, Math.round(a * f))) << 24 | 0xFFFFFF;
    }

    @Override protected void onBoundsChange(Rect b) {
        float in = 0.8f * dp;
        r.set(b.left + in, b.top + in, b.right - in, b.bottom - in);
        float rad = Math.min(r.width(), r.height()) / 2f;
        path.reset();
        path.addRoundRect(r, rad, rad, Path.Direction.CW);
        ver = -1;
    }

    private void build() {
        float df = rc.i("dark", 55) / 55f, sf = rc.i("spec", 60) / 60f, rf = rc.i("rim", 70) / 70f;
        base.setColor(Math.min(255, Math.round(140 * df)) << 24 | 0x07080C);
        body.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                new int[]{al(0x3D, sf), al(0x0D, sf), al(0x05, sf), al(0x1A, sf)}, new float[]{0, .35f, .7f, 1}, Shader.TileMode.CLAMP));
        rim.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                new int[]{al(0xD9, rf), al(0x1F, rf), al(0x05, rf), al(0x8C, rf)}, new float[]{0, .4f, .65f, 1}, Shader.TileMode.CLAMP));
        specShader = new RadialGradient(0, 0, Math.max(r.width() * 0.45f, 1),
                new int[]{al(0x66, sf), 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
        spec.setShader(specShader);
        sheenShader = new LinearGradient(0, 0, Math.max(r.width() * 0.35f, 1), 0,
                new int[]{0x00FFFFFF, al(0x2E, 1f), 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
        sheen.setShader(sheenShader);
        lastAccent = 0;
    }

    @Override public void draw(Canvas c) {
        if (r.isEmpty()) return;
        if (ver != rc.version) { ver = rc.version; build(); }
        int acc = ColorState.accent;
        if (acc != lastAccent) {
            lastAccent = acc;
            int a = acc & 0x00FFFFFF;
            caustic.setShader(new RadialGradient(r.right - r.width() * 0.18f, r.bottom, Math.max(r.width() * 0.5f, 1),
                    new int[]{0x66000000 | a, 0x00000000 | a}, null, Shader.TileMode.CLAMP));
        }
        c.drawPath(path, base);
        c.drawPath(path, body);
        c.save();
        c.clipPath(path);
        m.reset();
        m.postScale(1.6f, 0.42f);
        m.postTranslate(r.centerX(), r.top);
        specShader.setLocalMatrix(m);
        c.drawRect(r, spec);
        c.drawRect(r, caustic);
        int sh = rc.i("sheen", 50);
        boolean playing = AudioLevels.isPlaying();
        if (sh > 0) {
            float period = Math.max(1500f, 7000f - sh * 45f) * (playing ? 0.5f : 1f);
            float ph = (SystemClock.uptimeMillis() % (long) period) / period;
            m.reset();
            m.setTranslate(r.left - r.width() * 0.35f + ph * r.width() * 1.7f, 0);
            sheenShader.setLocalMatrix(m);
            c.drawRect(r, sheen);
        }
        c.restore();
        c.drawPath(path, rim);
        if ((sh > 0 && playing) || acc != ColorState.accent) invalidateSelf();
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter f) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
