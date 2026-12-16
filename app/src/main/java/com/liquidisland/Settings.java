package com.liquidisland;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

/** App-side settings store. The hooked process reads the same values through ConfigProvider. */
final class Settings {
    static final String AUTH = "com.liquidisland.config";
    static final Uri URI = Uri.parse("content://" + AUTH + "/cfg");

    static final String[][] DEF = {
            {"enabled", "1"},
            {"blur", String.valueOf(Config.BLUR_RADIUS_PX)},
            {"dark", "55"},
            {"spec", "60"},
            {"rim", "70"},
            {"sheen", "50"},
            {"colorMode", "0"},
            {"custom", String.valueOf(Config.ACCENT)},
            {"bars", "1"},
            {"barCount", "5"},
            {"barWidth", "34"},
            {"sens", "100"},
            {"synth", "0"},
            {"match", Config.MATCH},
    };

    static String def(String k) {
        for (String[] d : DEF) if (d[0].equals(k)) return d[1];
        return "";
    }
    static SharedPreferences sp(Context c) { return c.getSharedPreferences("cfg", Context.MODE_PRIVATE); }
    static SharedPreferences state(Context c) { return c.getSharedPreferences("state", Context.MODE_PRIVATE); }
    static String get(Context c, String k) { return sp(c).getString(k, def(k)); }
    static int geti(Context c, String k) {
        try { return Integer.parseInt(get(c, k)); } catch (Throwable t) { return Integer.parseInt(def(k)); }
    }
    static void put(Context c, String k, String v) {
        sp(c).edit().putString(k, v).apply();
        c.getContentResolver().notifyChange(URI, null);
    }
    static void resetAll(Context c) {
        sp(c).edit().clear().apply();
        c.getContentResolver().notifyChange(URI, null);
    }
}
