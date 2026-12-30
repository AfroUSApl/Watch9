package com.afrousapl.watch9;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import org.json.JSONObject;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Settings > About the app > More apps: the developer's other apps. Each one publishes the same update.json with its GitHub releases as this app. */
final class OtherApps {
    static final class One {
        final String name, icon, pkg, repo, apk, about;
        volatile JSONObject latest;              // update.json, once it was read
        volatile String note = "";               // what is happening, or how it ended
        volatile boolean busy, asked;
        volatile int session = -1;
        One(String name, String icon, String pkg, String repo, String apk, String about) { this.name = name; this.icon = icon; this.pkg = "com.afrousapl." + pkg; this.repo = repo; this.apk = apk; this.about = about; }
        String file(String f) { return "https://github.com/AfroUSApl/" + repo + "/releases/latest/download/" + f; }
    }
    static final One[] ALL = {
        new One("ChargeLog", "⚡", "chargelab", "ChargeLog", "ChargeLog.apk", "Charging and battery monitor: live watts, real battery health, every charge saved, AirPods battery."),
        // renamed: it keeps its first package name, or Android would take it for a different app
        new One("Vacuum", "🧹", "s5vacuum", "Vacuum", "Vacuum.apk", "Remote for robot vacuums running Valetudo, on your home network."),
        new One("Polperro 30L", "💧", "polperro30l", "Polperro30L", "Polperro30L.apk", "Remote for the Polperro L30 dehumidifier, laid out like its front panel: modes, humidity, schedules."),
    };
    private static final Map<Integer, One> sessions = new ConcurrentHashMap<>();
    private static volatile boolean checking;
    private static volatile long next;

    static PackageInfo installed(Context c, One a) { try { return c.getPackageManager().getPackageInfo(a.pkg, 0); } catch (Exception e) { return null; } }
    static boolean newer(One a, PackageInfo p) { JSONObject n = a.latest; return p != null && n != null && n.optLong("versionCode") > p.getLongVersionCode(); }
    /** Android does not always say that its question was closed. An install that is gone without an answer was cancelled. */
    static void tidy(Context c, One a) {
        int id = a.session;
        if (!a.asked || id == -1 || c.getPackageManager().getPackageInstaller().getSessionInfo(id) != null) return;
        PackageInfo p = installed(c, a);
        a.session = -1; a.busy = false; a.asked = false; a.note = p == null || newer(a, p) ? "Install cancelled" : "";
    }
    private static void changed() { WatchService.ui.post(() -> { Runnable r = WatchService.listener; if (r != null) r.run(); }); }

    /** Asks GitHub for the newest versions, at most once an hour, or a minute after it failed. */
    static void check() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (checking || next != 0 && now < next) return;
        checking = true;
        new Thread(() -> {
            boolean ok = true;
            for (One a : ALL) try { a.latest = info(a); } catch (Exception e) { ok = false; WatchService.log("! Could not check " + a.name + ": " + e); }
            next = now + (ok ? 3600_000 : 60_000); checking = false; changed();
        }).start();
    }
    private static JSONObject info(One a) throws Exception { return new JSONObject(new String(Updater.get(a.file("update.json"), 200_000), StandardCharsets.UTF_8)); }

    static void open(Activity act, One a) {
        Intent i = act.getPackageManager().getLaunchIntentForPackage(a.pkg);
        try { if (i != null) act.startActivity(i); } catch (Exception e) { WatchService.log("! Could not open " + a.name + ": " + e); }
    }
    static void page(Activity act, One a) { try { act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/AfroUSApl/" + a.repo))); } catch (Exception e) { WatchService.log("! No browser: " + e); } }

    /** Downloads the newest version, checks it, and hands it to Android, which asks the user. */
    static void install(Activity act, One a) {
        if (a.busy && !a.asked) return;
        if (!act.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(act).setTitle(L.t("One permission first")).setMessage(L.t("Android needs your permission before Watch9 can install apps. Turn on \"Allow from this source\", come back and tap Install again."))
                    .setPositiveButton(L.t("Open settings"), (d, i) -> act.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + act.getPackageName()))))
                    .setNegativeButton(L.t("Cancel"), null).show();
            return;
        }
        Context c = act.getApplicationContext();
        int old = a.session;
        a.session = -1; a.asked = false; a.busy = true; a.note = "Downloading…"; changed();
        new Thread(() -> {
            try {
                PackageInstaller pi = c.getPackageManager().getPackageInstaller();
                if (old != -1) try { pi.abandonSession(old); } catch (RuntimeException e) { /* already gone */ }
                JSONObject o = a.latest = info(a);
                byte[] apk = Updater.get(a.file(a.apk), 60_000_000);
                StringBuilder h = new StringBuilder();
                for (byte b : MessageDigest.getInstance("SHA-256").digest(apk)) h.append(String.format("%02x", b & 255));
                if (!h.toString().equalsIgnoreCase(o.getString("sha256"))) throw new IOException("The download is damaged. Please try again.");
                a.note = "Installing…"; changed();
                PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                sp.setAppPackageName(a.pkg);     // Android refuses the file if it holds a different app
                sp.setSize(apk.length);
                int id = pi.createSession(sp);
                try (PackageInstaller.Session s = pi.openSession(id)) {
                    try (OutputStream out = s.openWrite("app", 0, apk.length)) { out.write(apk); s.fsync(out); }
                    sessions.put(id, a); a.session = id;
                    s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Result.class).setAction("com.afrousapl.watch9.OTHER_APP"), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
                }
                WatchService.log(a.name + " " + o.optString("versionName") + " handed to Android (install " + id + ")");
            } catch (Exception e) {
                WatchService.log("! " + a.name + ": " + e);
                a.busy = false; a.note = e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException || e instanceof java.net.SocketTimeoutException ? "No answer from GitHub. Check the internet connection." : "It did not work. Please try again.";
                changed();
            }
        }).start();
    }

    public static class Result extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE), id = i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1);
            One a = sessions.get(id);
            WatchService.log("Android's answer for " + (a == null ? "an app" : a.name) + " (install " + id + "): " + st + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            if (a == null || a.session != id && a.session != -1) return;       // about an earlier try
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                a.asked = true; a.note = "Android is asking you to confirm"; changed();
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                try { if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception e) { WatchService.log("! No install question: " + e); }
                return;
            }
            sessions.remove(id); a.session = -1; a.busy = false; a.asked = false;
            a.note = st == PackageInstaller.STATUS_SUCCESS ? "" : st == PackageInstaller.STATUS_FAILURE_ABORTED ? "Install cancelled"
                    : st == PackageInstaller.STATUS_FAILURE_CONFLICT ? "A copy with a different signature is installed. Uninstall it first, then try again."
                    : st == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ? "This phone's Android version is too old for it" : st == PackageInstaller.STATUS_FAILURE_STORAGE ? "Not enough storage" : "Android could not install it";
            changed();
        }
    }
    private OtherApps() {}
}
