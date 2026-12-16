package com.liquidisland;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.audiofx.Visualizer;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Choreographer;

import java.util.ArrayList;
import java.util.List;

import de.robv.android.xposed.XposedBridge;

/**
 * - Detects the playing MediaSession, reads its cover art -> ColorState.
 * - Measures the real audio of that song with android.media.audiofx.Visualizer (FFT -> 5 bands).
 *   Tries the playing app's audio session first, then global session 0.
 */
final class AudioLevels implements Choreographer.FrameCallback {
    private static AudioLevels inst;
    private static volatile boolean playing;

    static AudioLevels get(Context c) {
        if (inst == null) inst = new AudioLevels(c.getApplicationContext() != null ? c.getApplicationContext() : c);
        return inst;
    }
    static boolean isPlaying() { return playing; }

    private final Context ctx;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<BarsDrawable> subs = new ArrayList<>();
    private final float[] cur = new float[5], tgt = new float[5];
    private Visualizer viz;
    private boolean vizFailed, looping, realAudio;
    private String trackKey = "";
    private long lastFftMs, vizStartMs;

    private AudioLevels(Context c) { ctx = c; h.post(poll); }

    void invalidateTrack() { trackKey = ""; }
    void kick() { ensureLoop(); }

    void register(BarsDrawable b) { if (!subs.contains(b)) subs.add(b); ensureLoop(); }
    void unregister(BarsDrawable b) { subs.remove(b); }

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            boolean p = false;
            try {
                MediaSessionManager msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
                for (MediaController mc : msm.getActiveSessions(null)) {
                    PlaybackState s = mc.getPlaybackState();
                    if (s != null && s.getState() == PlaybackState.STATE_PLAYING) {
                        p = true;
                        readTrack(mc);
                        break;
                    }
                }
            } catch (Throwable t) {
                AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
                p = am != null && am.isMusicActive();
            }
            if (p != playing) {
                playing = p;
                if (!p) { stopViz(); ColorState.resetToDefault(); trackKey = ""; }
                ensureLoop();
            }
            if (p && viz == null && !vizFailed) startViz();
            // Android 14+/16: a Visualizer can be created yet never deliver data -> give up and say so.
            if (p && viz != null && lastFftMs == 0 && SystemClock.uptimeMillis() - vizStartMs > 3000) {
                XposedBridge.log(Hook.TAG + ": capture created but no audio data arrived (blocked by Android 16?)");
                stopViz();
                vizFailed = true;
            }
            h.postDelayed(this, 500);
        }
    };

    private void readTrack(MediaController mc) {
        MediaMetadata md = mc.getMetadata();
        if (md == null) return;
        Bitmap art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (art == null) art = md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        String key = md.getString(MediaMetadata.METADATA_KEY_TITLE) + "|" + md.getString(MediaMetadata.METADATA_KEY_ARTIST)
                + "|" + (art == null ? 0 : System.identityHashCode(art));
        if (key.equals(trackKey)) return;
        trackKey = key;
        vizFailed = false; // new track -> retry capture
        if (art != null) { ColorState.fromBitmap(art); XposedBridge.log(Hook.TAG + ": cover color updated"); }
        ensureLoop();
    }

    private int playingSessionId() {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            List<?> cfgs = (List<?>) AudioManager.class.getMethod("getActivePlaybackConfigurations").invoke(am);
            for (Object c : cfgs) {
                try {
                    int sid = (Integer) c.getClass().getMethod("getSessionId").invoke(c);
                    if (sid > 0) return sid;
                } catch (Throwable ignored) { }
            }
        } catch (Throwable ignored) { }
        return 0;
    }

    private void startViz() {
        int[] tries = {playingSessionId(), 0};
        for (int sid : tries) {
            try {
                Visualizer v = new Visualizer(sid);
                v.setEnabled(false);
                v.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
                final int sr = v.getSamplingRate() / 1000;
                v.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                    @Override public void onWaveFormDataCapture(Visualizer vz, byte[] w, int r) {}
                    @Override public void onFftDataCapture(Visualizer vz, byte[] fft, int r) { bands(fft, sr); }
                }, Visualizer.getMaxCaptureRate(), false, true);
                v.setEnabled(true);
                viz = v;
                vizStartMs = SystemClock.uptimeMillis();
                lastFftMs = 0;
                XposedBridge.log(Hook.TAG + ": REAL audio capture ON (session " + sid + ")");
                return;
            } catch (Throwable t) {
                XposedBridge.log(Hook.TAG + ": capture failed for session " + sid + ": " + t);
            }
        }
        vizFailed = true;
        XposedBridge.log(Hook.TAG + ": real audio capture NOT available");
    }

    private void stopViz() {
        if (viz != null) { try { viz.setEnabled(false); viz.release(); } catch (Throwable ignored) {} viz = null; }
        realAudio = false;
    }

    private static final int[][] EDGES = {{40, 150}, {150, 500}, {500, 2000}, {2000, 6000}, {6000, 12000}};

    private void bands(byte[] fft, int sr) {
        int bins = fft.length / 2;
        float hz = sr / 2f / bins;
        float total = 0;
        for (int b = 0; b < 5; b++) {
            int lo = Math.max(1, (int) (EDGES[b][0] / hz)), hi = Math.min(bins - 1, (int) (EDGES[b][1] / hz));
            float peak = 0;
            for (int i = lo; i <= hi; i++) peak = Math.max(peak, (float) Math.hypot(fft[2 * i], fft[2 * i + 1]));
            float x = Math.min(1f, peak / 110f);
            tgt[b] = (float) Math.pow(x, 0.6) * (b >= 3 ? 1.6f : 1f);
            total += tgt[b];
        }
        lastFftMs = SystemClock.uptimeMillis();
        realAudio = true;
    }

    /** No measured audio available: calm breathing only (or the old fixed-tempo beat if enabled in Config). */
    private void idle() {
        float t = SystemClock.uptimeMillis() / 1000f;
        for (int i = 0; i < 5; i++) {
            float breathe = (float) (Math.sin(t * 2f + i * 0.9f) * .5 + .5);
            float v = .10f + .12f * breathe;
            if (RemoteConfig.get(ctx).b("synth", false)) {
                float phase = (t * Config.FALLBACK_BPM / 60f) % 1f;
                v += .6f * (float) Math.exp(-phase * 5.5f) * (1f - i * 0.12f);
            }
            tgt[i] = Math.min(1f, v);
        }
    }

    private void ensureLoop() {
        if (!looping && !subs.isEmpty()) { looping = true; Choreographer.getInstance().postFrameCallback(this); }
    }

    @Override public void doFrame(long ns) {
        boolean active = playing;
        if (!playing) for (int i = 0; i < 5; i++) tgt[i] = 0;
        else if (viz == null || SystemClock.uptimeMillis() - lastFftMs > 400) {
            if (viz != null) { for (int i = 0; i < 5; i++) tgt[i] = 0; } // capture running but silent
            else idle();
        }
        boolean moving = false;
        for (int i = 0; i < 5; i++) {
            float d = tgt[i] - cur[i];
            cur[i] += d * (d > 0 ? 0.65f : 0.16f);
            if (Math.abs(d) > 0.003f) moving = true;
        }
        boolean colorMoving = ColorState.step();
        float[] out = cur.clone();
        for (BarsDrawable b : subs) b.update(out, playing);
        if (active || moving || colorMoving) Choreographer.getInstance().postFrameCallback(this);
        else looping = false;
    }
}
