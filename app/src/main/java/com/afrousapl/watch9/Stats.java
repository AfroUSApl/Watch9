package com.afrousapl.watch9;

import android.content.*;
import android.content.pm.*;
import android.os.Build;

/** Counting users, only for those who said yes: one line after installing and one after each update, with the app version, Android version and phone model.
 * There is no ID in it, so two lines cannot be told to come from the same person. */
final class Stats {
    private static final String FORM = "https://docs.google.com/forms/d/e/1FAIpQLSdD5OyzgW9LA1rSQNrtPwf5e9bllnQO3pIeyfXjy3xfIugjkw/formResponse", FIELD = "entry.895901257";
    private static boolean busy;
    static boolean asked(Context c) { return WatchService.prefs(c).contains("stats"); }
    static boolean on(Context c) { return WatchService.prefs(c).getBoolean("stats", false); }
    static void choose(Context c, boolean on) { WatchService.prefs(c).edit().putBoolean("stats", on).apply(); send(c); }

    /** Does nothing without a yes, or if this version was counted already. Without internet it is tried again next time the app is opened. */
    static void send(Context a) {
        Context c = a.getApplicationContext(); SharedPreferences p = WatchService.prefs(c);
        if (!on(c) || busy) return;
        PackageInfo i;
        try { i = c.getPackageManager().getPackageInfo(c.getPackageName(), 0); } catch (PackageManager.NameNotFoundException e) { return; }
        int version = (int) i.getLongVersionCode(), before = p.getInt("statsVersion", 0);
        if (version == before) return;
        String text = line(before == 0 && i.firstInstallTime == i.lastUpdateTime, i.versionName, Build.VERSION.RELEASE, Build.MANUFACTURER, Build.MODEL);
        if ((c.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) { p.edit().putInt("statsVersion", version).apply(); WatchService.log("Test, not sent: " + text); return; }   // test builds are not users
        busy = true;
        new Thread(() -> {
            int answer = 0;
            try { if (on(c)) answer = ReportDialog.post(FORM, FIELD, text); } catch (Exception e) { WatchService.log("! Usage stats: " + e); }
            if (answer == 200) { p.edit().putInt("statsVersion", version).apply(); WatchService.log("Usage stats sent: " + text); } else if (answer != 0) WatchService.log("! Usage stats, the form answered " + answer);
            busy = false;
        }).start();
    }
    static String line(boolean fresh, String version, String android, String maker, String model) { return (fresh ? "install" : "update") + ", " + version + ", Android " + android + ", " + maker + " " + model; }
    private Stats() {}
}
