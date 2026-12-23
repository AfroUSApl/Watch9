package com.afrousapl.watch9;

import android.content.*;
import java.time.LocalDate;
import java.util.*;

/** Daily history kept on this phone, because the watch only remembers a short time. */
final class Health {
    static final String STEPS = "steps", HR = "hr", OX = "ox", SLEEP = "sleep";
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("health", Context.MODE_PRIVATE); }

    static int[] get(Context c, String kind, LocalDate day) {
        String s = p(c).getString(kind + "-" + day, "");
        if (s.isEmpty()) return new int[0];
        String[] a = s.split(",");
        int[] v = new int[a.length];
        try { for (int i = 0; i < a.length; i++) v[i] = Integer.parseInt(a[i]); } catch (NumberFormatException e) { return new int[0]; }
        return v;
    }
    static void put(Context c, String kind, LocalDate day, int[] v) {
        StringBuilder b = new StringBuilder();
        for (int x : v) b.append(b.length() == 0 ? "" : ",").append(x);
        p(c).edit().putString(kind + "-" + day, b.toString()).apply();
    }
    /** Keeps an earlier reading when the watch sends an empty slot. */
    static void merge(Context c, String kind, LocalDate day, int[] v) {
        int[] old = get(c, kind, day);
        boolean any = false;
        for (int i = 0; i < v.length; i++) { if (v[i] == 0 && i < old.length) v[i] = old[i]; any |= v[i] != 0; }
        if (any) put(c, kind, day, v);
    }
    static void prune(Context c) {
        String limit = LocalDate.now().minusDays(400).toString();
        SharedPreferences.Editor e = p(c).edit();
        for (String k : p(c).getAll().keySet()) if (k.substring(k.indexOf('-') + 1).compareTo(limit) < 0) e.remove(k);
        e.apply();
    }
    private Health() {}
}
