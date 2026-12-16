package com.liquidisland;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;

import java.util.Arrays;
import java.util.LinkedList;

/** Lets the hooked SystemUI process read settings and report back what it sees. */
public class ConfigProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
        MatrixCursor mc = new MatrixCursor(new String[]{"k", "v"});
        Context c = getContext();
        if (c == null) return mc;
        for (String[] d : Settings.DEF) mc.addRow(new Object[]{d[0], Settings.get(c, d[0])});
        return mc;
    }

    @Override public Bundle call(String method, String arg, Bundle extras) {
        Context c = getContext();
        if (c == null || method == null || arg == null) return Bundle.EMPTY;
        SharedPreferences st = Settings.state(c);
        switch (method) {
            case "hooked":
                st.edit().putLong("pingTime", System.currentTimeMillis()).putString("pingPkg", arg).apply();
                break;
            case "seen": {
                String cur = st.getString("seen", "");
                LinkedList<String> l = new LinkedList<>(Arrays.asList(cur.isEmpty() ? new String[0] : cur.split("\n")));
                l.remove(arg);
                l.addFirst(arg);
                while (l.size() > 30) l.removeLast();
                st.edit().putString("seen", TextUtils.join("\n", l)).apply();
                break;
            }
            case "matched":
                st.edit().putString("matched", arg).apply();
                break;
        }
        return Bundle.EMPTY;
    }

    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
