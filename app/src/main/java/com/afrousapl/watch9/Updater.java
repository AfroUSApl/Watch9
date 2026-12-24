package com.afrousapl.watch9;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.os.Build;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.json.JSONObject;

/** Updates the app from its GitHub releases. Android only accepts an APK signed with the same key. */
final class Updater {
    private static final String BASE = "https://github.com/AfroUSApl/Watch9/releases/latest/download/";
    static final String ACTION = "com.afrousapl.watch9.INSTALL_RESULT";
    private static volatile boolean checking, installing;

    static String versionName(Context c) { try { return info(c).versionName; } catch (Exception e) { return "?"; } }
    private static PackageInfo info(Context c) throws Exception { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0); }

    /** Set by the screenshot test only: offers the published version even if it is not newer. */
    static boolean pretendOld;
    private static Popup popup;            // the update window on screen, if any
    private static volatile boolean cancelled;

    /** Quiet checks run at most every 6 hours and only speak up when there is an update. */
    static void check(Activity a, boolean quiet) {
        SharedPreferences p = WatchService.prefs(a);
        long now = System.currentTimeMillis();
        if (quiet && (checking || installing || !p.getBoolean("autoupdate", true) || Math.abs(now - p.getLong("checked", 0)) < 6 * 3600_000L)) return;
        if (installing) { android.widget.Toast.makeText(a, L.t("An update is already being installed"), android.widget.Toast.LENGTH_SHORT).show(); return; }
        checking = true;   // a tap always gets its own window, even while a quiet check is running
        Popup w = quiet ? null : new Popup(a, "App update", "Checking for updates…", "");
        if (w != null) popup = w;
        new Thread(() -> {
            try {
                JSONObject o = new JSONObject(new String(get(BASE + "update.json", 200_000), StandardCharsets.UTF_8));
                p.edit().putLong("checked", now).putLong("latest", o.getLong("versionCode")).apply();
                boolean newer = pretendOld || o.getLong("versionCode") > info(a).getLongVersionCode();
                WatchService.log("Update check: newest is " + o.getString("versionName") + (newer ? " (new)" : ""));
                WatchService.ui.post(() -> {
                    if (gone(a) || quiet && (popup != null || installing)) return;
                    if (newer) { if (w != null) w.close(); offer(a, o); }
                    else if (w != null) w.end("You have the newest version", "Watch9 v" + versionName(a) + " is up to date.", null);
                });
            } catch (Exception e) {
                WatchService.log("! Update check failed: " + e);
                if (w != null) WatchService.ui.post(() -> w.end("Could not check for updates", reason(e), () -> check(a, false)));
            } finally { checking = false; }
        }).start();
    }
    /** One line for Settings. */
    static String state(Context c) {
        long l = WatchService.prefs(c).getLong("latest", 0); String v = "v" + versionName(c);
        try { return l == 0 ? v : l > info(c).getLongVersionCode() ? v + ", an update is ready" : v + ", up to date"; } catch (Exception e) { return v; }
    }
    private static boolean gone(Activity a) { return a.isFinishing() || a.isDestroyed(); }
    private static String reason(Exception e) {
        if (e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException || e instanceof java.net.SocketTimeoutException) return "No answer from GitHub. Check the internet connection and try again.";
        return e.getMessage() == null ? e.toString() : e.getMessage();
    }
    private static String size(long b) { return b >= 1_000_000 ? String.format(L.numbers(), "%.1f MB", b / 1e6) : Math.max(1, b / 1000) + " KB"; }
    private static String bullets(String notes) { return notes.trim().replaceAll("(?m)^- ", "•  "); }

    private static AlertDialog offer;
    private static void offer(Activity a, JSONObject o) {
        if (gone(a) || offer != null && offer.isShowing()) return;
        long n = o.optLong("size", 0);
        offer = new AlertDialog.Builder(a).setTitle(L.t("Watch9 v" + o.optString("versionName") + " is available"))
                .setMessage(L.t("Installed: v" + versionName(a) + (n > 0 ? "  ·  Download: " + size(n) : "") + "\n\nWhat's new") + "\n" + bullets(o.optString("notes")))
                .setPositiveButton(L.t("Download and install"), (d, i) -> install(a, o)).setNegativeButton(L.t("Later"), null).show();
    }
    private static void install(Activity a, JSONObject o) {
        if (installing || gone(a)) return;
        if (!a.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(a).setTitle(L.t("One permission first")).setMessage(L.t("Android needs your permission before Watch9 can install its own updates. Turn on \"Allow from this source\", come back and tap Check for updates again."))
                    .setPositiveButton(L.t("Open settings"), (d, i) -> a.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + a.getPackageName()))))
                    .setNegativeButton(L.t("Cancel"), null).show();
            return;
        }
        installing = true; cancelled = false;
        String v = "Watch9 v" + o.optString("versionName");
        Popup w = popup = new Popup(a, "Updating", "Downloading " + v + "…", "Starting…");
        w.onCancel(() -> cancelled = true);
        w.retry = () -> install(a, o);
        Context c = a.getApplicationContext();
        long total = o.optLong("size", 0);
        new Thread(() -> {
            try {
                byte[] apk = get(BASE + "Watch9.apk", 60_000_000, (done, len) -> {
                    long all = len > 0 ? len : total;
                    WatchService.ui.post(() -> w.progress(all > 0 ? (int) (done * 100 / all) : -1, size(done) + (all > 0 ? " of " + size(all) + "  ·  " + done * 100 / all + "%" : "")));
                });
                Thread.sleep(500);   // the file is small; leaves time to read the window
                if (cancelled) throw new Stopped();
                WatchService.ui.post(() -> w.step("✓  Downloaded, " + size(apk.length) + "\nChecking the file…", ""));
                StringBuilder h = new StringBuilder();
                for (byte b : MessageDigest.getInstance("SHA-256").digest(apk)) h.append(String.format("%02x", b & 255));
                if (!h.toString().equalsIgnoreCase(o.getString("sha256"))) throw new IOException("The download is damaged. Please try again.");
                Thread.sleep(500);
                if (cancelled) throw new Stopped();
                WatchService.ui.post(() -> { w.noCancel(); w.step("✓  Downloaded, " + size(apk.length) + "\n✓  File checked\nInstalling " + v + "…", "Watch9 closes by itself to finish the update. Android may ask you to confirm first."); });
                WatchService.prefs(c).edit().putString("newNotes", bullets(o.optString("notes"))).putLong("newCode", o.getLong("versionCode")).commit();
                handOver(c, apk, w);
            } catch (Stopped e) {
                WatchService.log("Update cancelled");
                WatchService.ui.post(() -> { w.close(); android.widget.Toast.makeText(c, L.t("Update cancelled"), android.widget.Toast.LENGTH_SHORT).show(); });
            } catch (Exception e) {
                WatchService.log("! Update failed: " + e);
                WatchService.ui.post(() -> w.end("Update failed", reason(e), w.retry));
            } finally { installing = false; }
        }).start();
    }
    /** Gives the file to Android. Installs left over from an earlier try are cleared first, because they can hold up the new one. */
    private static void handOver(Context c, byte[] apk, Popup w) throws IOException {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        for (PackageInstaller.SessionInfo old : pi.getMySessions()) try { pi.abandonSession(old.getSessionId()); WatchService.log("Cleared an unfinished install"); } catch (RuntimeException e) { WatchService.log("! Could not clear an unfinished install: " + e.getMessage()); }
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(c.getPackageName());
        sp.setSize(apk.length);
        if (Build.VERSION.SDK_INT >= 31) sp.setRequireUserAction(forceQuestion ? PackageInstaller.SessionParams.USER_ACTION_REQUIRED : PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);    // an app may update itself without a second question
        int id = pi.createSession(sp);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (OutputStream out = s.openWrite("app", 0, apk.length)) { out.write(apk); s.fsync(out); }
            int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            session = id; asked = false;
            WatchService.log("Update downloaded, handing it to Android (install " + id + ")");
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Result.class).setAction(ACTION), fl).getIntentSender());
        }
        WatchService.ui.post(() -> watch(c, w, id, android.os.SystemClock.elapsedRealtime(), 0));
    }
    private static volatile int session = -1;
    private static volatile boolean asked;      // Android is showing its own question
    private static final int PATIENCE = 25;
    /** Android does not always say that an install stopped (before Android 14 it says nothing when its question is closed by a tap beside it), so this looks for itself every second. */
    private static void watch(Context c, Popup w, int id, long since, int said) {
        if (session != id) return;
        PackageInstaller.SessionInfo i = c.getPackageManager().getPackageInstaller().getSessionInfo(id);
        long sec = (android.os.SystemClock.elapsedRealtime() - since) / 1000;
        if (i == null) {
            // Finished or refused. The answer normally arrives at the same moment, so give it a little time.
            WatchService.ui.postDelayed(() -> { if (session != id) return; session = -1; WatchService.log("! Install " + id + " ended after " + sec + " s without an answer"); w.end("Not updated", "Android stopped the update without giving a reason. Please try again.", w.retry); }, 4000);
            return;
        }
        int now = sec >= 120 ? 4 : sec >= 60 ? 3 : sec >= PATIENCE ? 2 : sec >= 10 ? 1 : 0;
        if (now > said) WatchService.log("Install " + id + " still open after " + sec + " s, progress " + Math.round(i.getProgress() * 100) + "%, active " + i.isActive() + (asked ? ", Android asked" : ""));
        if (now >= 2 && said < 2) w.stuck(() -> {
            session = -1;
            try { c.getPackageManager().getPackageInstaller().abandonSession(id); WatchService.log("Install " + id + " stopped by you after " + sec + " s"); } catch (RuntimeException e) { WatchService.log("! Could not stop install " + id + ": " + e.getMessage()); }
        });
        WatchService.ui.postDelayed(() -> watch(c, w, id, since, Math.max(now, said)), 1000);
    }
    static boolean forceQuestion;     // update test only
    /** Used by the update test only: installs a file as if it had been downloaded. */
    static void test(Activity a, String file) {
        Popup w = popup = new Popup(a, "Updating", "Installing the test update…", "");
        w.retry = () -> test(a, file); w.noCancel();
        new Thread(() -> { try { handOver(a.getApplicationContext(), java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(file)), w); } catch (Exception e) { WatchService.log("! Update failed: " + e); } }).start();
    }
    /** Shown once, the first time the new version is opened. */
    static void whatsNew(Activity a) {
        SharedPreferences p = WatchService.prefs(a);
        try { if (p.getLong("newCode", 0) != info(a).getLongVersionCode()) return; } catch (Exception e) { return; }
        String n = p.getString("newNotes", "");
        p.edit().remove("newCode").remove("newNotes").apply();
        a.getSystemService(NotificationManager.class).cancel(3);
        new AlertDialog.Builder(a).setTitle(L.t("Updated to v" + versionName(a))).setMessage(L.t("What's new") + "\n" + n).setPositiveButton(L.t("OK"), null).show();
    }
    private static final class Stopped extends Exception {}
    private interface Progress { void at(long done, long total); }

    /** The update window: a title, what is happening, a bar and a line of detail. */
    private static final class Popup {
        private final Activity a;
        private final AlertDialog d;
        private final android.widget.TextView label, detail;
        private final android.widget.ProgressBar bar;
        Runnable retry;
        Popup(Activity a, String title, String what, String more) {
            this.a = a;
            android.widget.LinearLayout l = new android.widget.LinearLayout(a);
            l.setOrientation(android.widget.LinearLayout.VERTICAL); l.setPadding(Ui.dp(a, 24), Ui.dp(a, 14), Ui.dp(a, 24), Ui.dp(a, 8));
            label = new android.widget.TextView(a); label.setTextSize(16); label.setLineSpacing(0, 1.25f); label.setText(L.t(what)); label.setTextColor(Ui.dark(a) ? 0xFFE8EDEA : 0xFF1C2320); l.addView(label);
            bar = new android.widget.ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal); bar.setMax(100); bar.setIndeterminate(true);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.accent(a))); bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.accent(a)));
            android.widget.LinearLayout.LayoutParams p = new android.widget.LinearLayout.LayoutParams(-1, Ui.dp(a, 20)); p.topMargin = Ui.dp(a, 12); l.addView(bar, p);
            detail = new android.widget.TextView(a); detail.setTextSize(14); detail.setText(L.t(more)); l.addView(detail);
            d = new AlertDialog.Builder(a).setTitle(L.t(title)).setView(l).setCancelable(false).setNegativeButton(L.t("Cancel"), null).setPositiveButton(L.t("Try again"), null).create();
            d.show();
            d.getButton(-1).setVisibility(android.view.View.GONE);
        }
        void onCancel(Runnable r) { d.getButton(-2).setOnClickListener(v -> { r.run(); label.setText(L.t("Cancelling…")); v.setEnabled(false); }); }
        void noCancel() { d.getButton(-2).setEnabled(false); }
        void progress(int percent, String s) { bar.setIndeterminate(percent < 0); if (percent >= 0) bar.setProgress(Math.min(100, percent)); detail.setText(s); }
        /** Offers a way out when Android takes too long. */
        void stuck(Runnable stop) {
            if (gone(a) || !d.isShowing()) return;
            detail.setText(L.t("Android is taking longer than usual. Look for a question from Android or Play Protect, wait a little more, or tap Try again."));
            android.widget.Button t = d.getButton(-1), x = d.getButton(-2);
            t.setVisibility(android.view.View.VISIBLE); t.setOnClickListener(v -> { stop.run(); close(); if (retry != null) retry.run(); });
            x.setEnabled(true); x.setOnClickListener(v -> { stop.run(); close(); });
        }
        void step(String what, String more) { bar.setIndeterminate(true); label.setText(L.t(what)); detail.setText(L.t(more)); }
        /** Leaves the window open with the outcome. */
        void end(String title, String text, Runnable again) {
            if (gone(a) || !d.isShowing()) return;
            d.setTitle(L.t(title)); label.setText(L.t(text)); bar.setVisibility(android.view.View.GONE); detail.setText("");
            android.widget.Button ok = d.getButton(-2), t = d.getButton(-1);
            ok.setEnabled(true); ok.setText(L.t("Close")); ok.setOnClickListener(v -> close());
            if (again != null) { t.setVisibility(android.view.View.VISIBLE); t.setOnClickListener(v -> { close(); again.run(); }); }
        }
        void close() { if (!gone(a) && d.isShowing()) d.dismiss(); if (popup == this) popup = null; }
    }

    static byte[] get(String url, int max) throws IOException { try { return get(url, max, null); } catch (Stopped e) { throw new IOException(e); } }
    private static byte[] get(String url, int max, Progress report) throws IOException, Stopped {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();   // follows GitHub's https redirects
        h.setConnectTimeout(15_000); h.setReadTimeout(30_000); h.setUseCaches(false);
        try {
            if (h.getResponseCode() != 200) throw new IOException("the server answered " + h.getResponseCode());
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            try (InputStream in = h.getInputStream()) {
                byte[] b = new byte[32768];
                for (int n; (n = in.read(b)) > 0; ) {
                    o.write(b, 0, n);
                    if (o.size() > max) throw new IOException("the file is too big");
                    if (report != null) { if (cancelled) throw new Stopped(); report.at(o.size(), h.getContentLengthLong()); }
                }
            }
            return o.toByteArray();
        } finally { h.disconnect(); }
    }

    public static class Result extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE), id = i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1);
            WatchService.log("Android's answer for install " + id + ": " + st + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            if (id != session && session != -1) return;      // about an earlier try
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) asked = true; else session = -1;
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } else if (st != PackageInstaller.STATUS_SUCCESS) {
                String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                WatchService.log("! Install did not finish: " + m);
                boolean stopped = st == PackageInstaller.STATUS_FAILURE_ABORTED;
                String t = stopped ? "The install was cancelled. Your current version is still in place." : "Android could not install the update: " + m;
                Popup w = popup;
                if (w != null) w.end("Not updated", t, w.retry); else android.widget.Toast.makeText(c, L.t(t), android.widget.Toast.LENGTH_LONG).show();
            }
        }
    }
    private Updater() {}
}
