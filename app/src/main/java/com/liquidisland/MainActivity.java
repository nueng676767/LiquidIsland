package com.liquidisland;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.LinearInterpolator;
import android.widget.*;

import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final int WHITE = 0xFFFFFFFF, SOFT = 0xB3FFFFFF, GREEN = 0xFF4ADE80, RED = 0xFFF87171;

    private FrameLayout root;
    private final Handler h = new Handler(Looper.getMainLooper());
    private float d;
    private boolean onboarding;
    private final TextView[] mark = new TextView[4];
    private TextView grantBtn, restartRowBtn;
    private int rootState;
    private LinearLayout seenBox;
    private TextView segCover, segFixed;
    private SeekBar hueBar;

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (onboarding) { refreshChecks(); h.postDelayed(this, 1500); }
        }
    };

    private int dp(int v) { return Math.round(v * d); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        root = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0D3B3F, 0xFF0B2236, 0xFF0A1420, 0xFF08121B});
        root.setBackground(bg);
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            Insets i = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        if (!Settings.state(this).getBoolean("onboarded", false)) showOnboarding(); else showSettings();
    }

    @Override protected void onResume() {
        super.onResume();
        if (onboarding) { h.removeCallbacks(poll); h.post(poll); }
        else if (seenBox != null) fillSeen();
    }

    @Override protected void onPause() { super.onPause(); h.removeCallbacks(poll); }

    private void show(View v) {
        root.removeAllViews();
        root.addView(v, new FrameLayout.LayoutParams(-1, -1));
    }


    private GradientDrawable glassBg(float radDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x2EFFFFFF, 0x14FFFFFF});
        g.setCornerRadius(dp((int) radDp));
        g.setStroke(Math.max(1, dp(1)), 0x33FFFFFF);
        return g;
    }

    private TextView tv(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private TextView button(String s, boolean big) {
        TextView t = tv(s, big ? 18 : 15, WHITE);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF0A5A99, 0xFF0B74B8});
        g.setCornerRadius(dp(40));
        g.setStroke(Math.max(1, dp(1)), 0x66FFFFFF);
        t.setBackground(g);
        t.setPadding(dp(big ? 20 : 18), dp(big ? 18 : 10), dp(big ? 20 : 18), dp(big ? 18 : 10));
        t.setClickable(true);
        return t;
    }

    private LinearLayout vbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(0x22FFFFFF);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
        return v;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    // ------------------------------------------------------------------ onboarding / status

    private void showOnboarding() {
        onboarding = true;
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = vbox();
        col.setPadding(dp(20), dp(16), dp(20), dp(20));
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));

        col.addView(new LogoView(this), new LinearLayout.LayoutParams(-1, dp(190)));
        TextView title = tv("Liquid Island", 38, WHITE);
        title.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        title.setGravity(Gravity.CENTER);
        col.addView(title, new LinearLayout.LayoutParams(-1, -2));
        TextView sub = tv("A few checks and your island turns to glass.", 16, SOFT);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(8);
        col.addView(sub, sp);

        LinearLayout card = vbox();
        card.setBackground(glassBg(30));
        card.setPadding(dp(16), dp(6), dp(16), dp(6));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(28);
        col.addView(card, cp);

        card.addView(row(0, "Xposed framework", "Install LSPosed or Vector and enable Liquid Island", null));
        card.addView(divider());
        card.addView(row(1, "Scope", "Add System UI to the module scope", null));
        card.addView(divider());
        grantBtn = button("Grant", false);
        grantBtn.setOnClickListener(v -> requestRoot());
        card.addView(row(2, "Root access", "Lets the app restart SystemUI", grantBtn));
        card.addView(divider());
        restartRowBtn = button("Restart", false);
        restartRowBtn.setOnClickListener(v -> confirmRestart());
        card.addView(row(3, "SystemUI hooked", "Restart SystemUI to load the module", restartRowBtn));

        TextView hint = tv("You can run these checks again from Status.", 14, 0x80FFFFFF);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = dp(14);
        col.addView(hint, hp);

        View spacer = new View(this);
        col.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView cont = button("Continue", true);
        cont.setOnClickListener(v -> {
            Settings.state(this).edit().putBoolean("onboarded", true).apply();
            onboarding = false;
            h.removeCallbacks(poll);
            showSettings();
        });
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(-1, -2);
        kp.topMargin = dp(24);
        col.addView(cont, kp);

        show(sv);
        refreshChecks();
        h.removeCallbacks(poll);
        h.postDelayed(poll, 1500);
    }

    private View row(int idx, String title, String desc, TextView btn) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(14), 0, dp(14));
        TextView m = tv("○", 22, 0x99FFFFFF);
        m.setGravity(Gravity.CENTER);
        mark[idx] = m;
        r.addView(m, new LinearLayout.LayoutParams(dp(34), -2));
        LinearLayout t = vbox();
        t.addView(tv(title, 18, WHITE));
        TextView ds = tv(desc, 14, SOFT);
        t.addView(ds);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.leftMargin = dp(8);
        r.addView(t, tp);
        if (btn != null) {
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
            bp.leftMargin = dp(8);
            r.addView(btn, bp);
        }
        return r;
    }

    private void setMark(int i, int state) {
        TextView m = mark[i];
        if (m == null) return;
        if (state == 1) { m.setText("✓"); m.setTextColor(GREEN); }
        else if (state == 2) { m.setText("✕"); m.setTextColor(RED); }
        else { m.setText("○"); m.setTextColor(0x99FFFFFF); }
    }

    private boolean hooked() {
        long ping = Settings.state(this).getLong("pingTime", 0);
        long boot = System.currentTimeMillis() - SystemClock.elapsedRealtime();
        return ping > boot;
    }

    private void refreshChecks() {
        boolean hk = hooked();
        setMark(0, (ModuleStatus.isActive() || hk) ? 1 : 2);
        setMark(1, hk ? 1 : 0);
        setMark(2, rootState);
        setMark(3, hk ? 1 : 0);
        if (grantBtn != null) {
            grantBtn.setVisibility(rootState == 1 ? View.GONE : View.VISIBLE);
            grantBtn.setText(rootState == 2 ? "Retry" : "Grant");
        }
        if (restartRowBtn != null) restartRowBtn.setVisibility(hk ? View.GONE : View.VISIBLE);
    }

    private void requestRoot() {
        new Thread(() -> {
            String[] r = Shell.su("id");
            rootState = "0".equals(r[0]) ? 1 : 2;
            runOnUiThread(this::refreshChecks);
        }).start();
    }

    private void confirmRestart() {
        new AlertDialog.Builder(this)
                .setTitle("Restart SystemUI?")
                .setMessage("The status bar and island will disappear for a few seconds. Root is required.")
                .setPositiveButton("Restart", (dlg, w) -> new Thread(() -> {
                    String[] r = Shell.restartSystemUi();
                    rootState = "0".equals(r[0]) ? 1 : 2;
                    runOnUiThread(() -> {
                        refreshChecks();
                        toast("0".equals(r[0]) ? "Restarting SystemUI…" : "Couldn't restart: " + r[1]);
                    });
                }).start())
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ------------------------------------------------------------------ settings

    private void showSettings() {
        onboarding = false;
        LinearLayout page = vbox();
        ScrollView sv = new ScrollView(this);
        LinearLayout col = vbox();
        col.setPadding(dp(16), dp(12), dp(16), dp(16));
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));
        page.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView ttl = tv("Liquid Island", 28, WHITE);
        ttl.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        head.addView(ttl, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView status = button("Status", false);
        status.setOnClickListener(v -> showOnboarding());
        head.addView(status, new LinearLayout.LayoutParams(-2, -2));
        col.addView(head);

        LinearLayout c1 = section(col, "General");
        sw(c1, "Enable liquid glass", "enabled", true);

        LinearLayout c2 = section(col, "Glass");
        seek(c2, "Background blur", "blur", 0, 100, 1, " px");
        seek(c2, "Darkness", "dark", 0, 100, 1, "%");
        seek(c2, "Top highlight", "spec", 0, 100, 1, "%");
        seek(c2, "Edge light", "rim", 0, 100, 1, "%");
        seek(c2, "Moving shine (0 = off)", "sheen", 0, 100, 1, "%");

        LinearLayout c3 = section(col, "Color");
        buildColorSection(c3);

        LinearLayout c4 = section(col, "Music bars");
        sw(c4, "Show bars while music plays", "bars", true);
        seek(c4, "Number of bars", "barCount", 3, 9, 1, "");
        seek(c4, "Thickness", "barWidth", 20, 80, 10, " dp");
        seek(c4, "Sensitivity", "sens", 50, 250, 1, "%");
        sw(c4, "Fake beat if real audio can't be captured", "synth", false);

        LinearLayout c5 = section(col, "Advanced");
        c5.addView(tv("Window match (regex)", 14, SOFT));
        final EditText et = new EditText(this);
        et.setText(Settings.get(this, "match"));
        et.setTextColor(WHITE);
        et.setTextSize(14);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable e) {
                String v = e.toString();
                try { Pattern.compile(v); et.setError(null); Settings.put(MainActivity.this, "match", v); }
                catch (Throwable t) { et.setError("Not a valid pattern"); }
            }
        });
        c5.addView(et);
        c5.addView(tv("Windows seen in System UI (tap one that is your island)", 14, SOFT));
        seenBox = vbox();
        c5.addView(seenBox);
        fillSeen();
        TextView reset = button("Reset all settings", false);
        reset.setOnClickListener(v -> { Settings.resetAll(this); showSettings(); toast("Settings reset"); });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-2, -2);
        rp.topMargin = dp(12);
        c5.addView(reset, rp);

        TextView restart = button("Restart SystemUI", true);
        restart.setOnClickListener(v -> confirmRestart());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.setMargins(dp(16), dp(8), dp(16), dp(16));
        page.addView(restart, bp);

        show(page);
    }

    private LinearLayout section(LinearLayout parent, String name) {
        TextView t = tv(name, 14, 0xFF7DD3FC);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = dp(20);
        tp.bottomMargin = dp(6);
        tp.leftMargin = dp(6);
        parent.addView(t, tp);
        LinearLayout card = vbox();
        card.setBackground(glassBg(24));
        card.setPadding(dp(16), dp(10), dp(16), dp(10));
        parent.addView(card, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    private void sw(LinearLayout card, String label, final String key, boolean unused) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextColor(WHITE);
        s.setTextSize(16);
        s.setPadding(0, dp(8), 0, dp(8));
        s.setChecked("1".equals(Settings.get(this, key)));
        s.setOnCheckedChangeListener((b, on) -> Settings.put(this, key, on ? "1" : "0"));
        card.addView(s, new LinearLayout.LayoutParams(-1, -2));
    }

    private static String fmt(int v, int div, String suffix) {
        return (div == 1 ? String.valueOf(v) : String.valueOf(Math.round(v * 10f / div) / 10f)) + suffix;
    }

    private void seek(LinearLayout card, final String label, final String key, final int min, final int max, final int div, final String suffix) {
        final TextView t = tv(label + ": " + fmt(Settings.geti(this, key), div, suffix), 14, SOFT);
        t.setPadding(0, dp(8), 0, 0);
        card.addView(t);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Settings.geti(this, key) - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                int v = p + min;
                t.setText(label + ": " + fmt(v, div, suffix));
                if (user) Settings.put(MainActivity.this, key, String.valueOf(v));
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        card.addView(sb, new LinearLayout.LayoutParams(-1, -2));
    }

    private void styleSegs() {
        boolean fixed = Settings.geti(this, "colorMode") == 1;
        segCover.setBackground(segBg(!fixed));
        segFixed.setBackground(segBg(fixed));
    }

    private GradientDrawable segBg(boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(30));
        g.setColor(on ? 0xFF0B74B8 : 0x14FFFFFF);
        g.setStroke(Math.max(1, dp(1)), 0x44FFFFFF);
        return g;
    }

    private void buildColorSection(LinearLayout card) {
        LinearLayout seg = new LinearLayout(this);
        segCover = tv("From cover art", 14, WHITE);
        segFixed = tv("Fixed color", 14, WHITE);
        for (TextView t : new TextView[]{segCover, segFixed}) {
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(8), dp(10), dp(8), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(dp(3), dp(4), dp(3), dp(4));
            seg.addView(t, lp);
        }
        segCover.setOnClickListener(v -> { Settings.put(this, "colorMode", "0"); styleSegs(); });
        segFixed.setOnClickListener(v -> { Settings.put(this, "colorMode", "1"); styleSegs(); });
        card.addView(seg);
        styleSegs();

        int[] sw = {0xFFF8594E, 0xFF2F8CFF, 0xFF9B5CFF, 0xFF3FD17A, 0xFFFF5FA2, 0xFFFFB020, 0xFFFFFFFF};
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(8), 0, dp(4));
        for (final int c : sw) {
            View v = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(c);
            g.setStroke(Math.max(1, dp(1)), 0x66FFFFFF);
            v.setBackground(g);
            v.setOnClickListener(x -> {
                Settings.put(this, "custom", String.valueOf(c));
                Settings.put(this, "colorMode", "1");
                float[] hsv = new float[3];
                Color.colorToHSV(c, hsv);
                hueBar.setProgress((int) hsv[0]);
                styleSegs();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.rightMargin = dp(10);
            row.addView(v, lp);
        }
        card.addView(row);

        card.addView(tv("Hue (fixed color)", 14, SOFT));
        hueBar = new SeekBar(this);
        hueBar.setMax(360);
        float[] hsv = new float[3];
        Color.colorToHSV(Settings.geti(this, "custom"), hsv);
        hueBar.setProgress((int) hsv[0]);
        hueBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (!user) return;
                int col = Color.HSVToColor(new float[]{p, 0.72f, 1f});
                Settings.put(MainActivity.this, "custom", String.valueOf(col));
                Settings.put(MainActivity.this, "colorMode", "1");
                styleSegs();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        card.addView(hueBar);
    }

    private void fillSeen() {
        seenBox.removeAllViews();
        String raw = Settings.state(this).getString("seen", "");
        if (raw.isEmpty()) {
            seenBox.addView(tv("Nothing yet. Enable the module, restart SystemUI, then reopen this screen.", 13, 0x80FFFFFF));
            return;
        }
        for (String line : raw.split("\n")) {
            String[] p = line.split("\t", 2);
            final String title = p[0], cls = p.length > 1 ? p[1] : "";
            TextView t = tv(title + "\n" + cls, 13, WHITE);
            t.setPadding(0, dp(8), 0, dp(8));
            t.setOnClickListener(v -> {
                String re = (title.isEmpty() || title.equals("null")) ? Pattern.quote(cls) : Pattern.quote(title);
                Settings.put(this, "match", re);
                showSettings();
                toast("Match updated");
            });
            seenBox.addView(t);
        }
    }

    // ------------------------------------------------------------------ logo

    static class LogoView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private float ph;
        private final ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);

        LogoView(Context c) {
            super(c);
            va.setDuration(1600);
            va.setRepeatCount(ValueAnimator.INFINITE);
            va.setInterpolator(new LinearInterpolator());
            va.addUpdateListener(a -> { ph = (float) a.getAnimatedValue(); invalidate(); });
        }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); va.start(); }
        @Override protected void onDetachedFromWindow() { va.cancel(); super.onDetachedFromWindow(); }

        @Override protected void onDraw(Canvas c) {
            float d = getResources().getDisplayMetrics().density;
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            p.setShader(new RadialGradient(cx, cy, getWidth() * 0.42f, 0x55F8594E, 0x00F8594E, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, getWidth() * 0.42f, p);
            r.set(cx - 120 * d, cy - 46 * d, cx + 120 * d, cy + 46 * d);
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[]{0x66FFFFFF, 0x1AFFFFFF, 0x66101820}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, 46 * d, 46 * d, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f * d);
            p.setColor(0x99FFFFFF);
            c.drawRoundRect(r, 46 * d, 46 * d, p);
            p.setStyle(Paint.Style.FILL);
            float bw = 7 * d, gap = 7 * d;
            float x0 = cx + 120 * d - 28 * d - (5 * bw + 4 * gap);
            for (int i = 0; i < 5; i++) {
                float v = (float) (Math.sin(ph * 2 * Math.PI + i * 1.1) * 0.5 + 0.5);
                float h = (10 + v * 40) * d;
                p.setShader(new LinearGradient(0, cy - h / 2, 0, cy + h / 2, 0xFFFF9A8F, 0xFFF8594E, Shader.TileMode.CLAMP));
                float x = x0 + i * (bw + gap);
                c.drawRoundRect(x, cy - h / 2, x + bw, cy + h / 2, bw / 2, bw / 2, p);
            }
            p.setShader(null);
            p.setColor(0xFFF8594E);
            c.drawCircle(cx - 120 * d + 36 * d, cy, 9 * d, p);
        }
    }
}
