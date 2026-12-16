package com.liquidisland;

import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import de.robv.android.xposed.XposedBridge;

/** Hooked-process side: reads settings from the module app and applies changes live. */
final class RemoteConfig {
    private static RemoteConfig inst;

    static synchronized RemoteConfig get(Context c) {
        if (inst == null) inst = new RemoteConfig(c.getApplicationContext() != null ? c.getApplicationContext() : c);
        return inst;
    }

    volatile int version;
    final CopyOnWriteArrayList<Runnable> listeners = new CopyOnWriteArrayList<>();
    private final Context ctx;
    private final Handler bg, ui = new Handler(Looper.getMainLooper());
    private volatile Map<String, String> m = new HashMap<>();
    private boolean warned;

    private RemoteConfig(Context c) {
        ctx = c;
        HandlerThread ht = new HandlerThread("li-config");
        ht.start();
        bg = new Handler(ht.getLooper());
        try {
            ctx.getContentResolver().registerContentObserver(Settings.URI, false, new ContentObserver(ui) {
                @Override public void onChange(boolean selfChange) { reload(); }
            });
        } catch (Throwable t) { XposedBridge.log(Hook.TAG + ": observer " + t); }
        reload();
        bg.postDelayed(new Runnable() {
            @Override public void run() { reload(); bg.postDelayed(this, 5000); }
        }, 5000);
    }

    void reload() {
        bg.post(() -> {
            try (Cursor c = ctx.getContentResolver().query(Settings.URI, null, null, null, null)) {
                if (c == null) return;
                Map<String, String> tmp = new HashMap<>();
                while (c.moveToNext()) tmp.put(c.getString(0), c.getString(1));
                if (!tmp.equals(m)) {
                    m = tmp;
                    version++;
                    ui.post(() -> { for (Runnable r : listeners) r.run(); });
                }
            } catch (Throwable t) {
                if (!warned) { warned = true; XposedBridge.log(Hook.TAG + ": cannot read settings (using defaults): " + t); }
            }
        });
    }

    void ping(final String method, final String arg) {
        bg.post(() -> {
            try { ctx.getContentResolver().call(Settings.URI, method, arg, null); } catch (Throwable ignored) { }
        });
    }

    int i(String k, int d) {
        String v = m.get(k);
        try { return v == null ? d : Integer.parseInt(v); } catch (Throwable t) { return d; }
    }
    boolean b(String k, boolean d) { String v = m.get(k); return v == null ? d : "1".equals(v); }
    String s(String k, String d) { String v = m.get(k); return v == null || v.isEmpty() ? d : v; }
}
