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
import java.nio.file.Files;
import java.security.MessageDigest;
import org.json.JSONObject;

/** Updates the app from its GitHub releases. Android only accepts an APK signed with the same key. */
final class Updater {
    private static final String BASE = "https://github.com/AfroUSApl/Watch9/releases/latest/download/";
    static final String ACTION = "com.afrousapl.watch9.INSTALL_RESULT";
    private static boolean working;

    static String versionName(Context c) { try { return info(c).versionName; } catch (Exception e) { return "?"; } }
    private static PackageInfo info(Context c) throws Exception { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0); }

    /** Quiet checks run at most every 6 hours and only speak up when there is an update. */
    static void check(Activity a, boolean quiet) {
        SharedPreferences p = WatchService.prefs(a);
        long now = System.currentTimeMillis();
        if (working || quiet && (!p.getBoolean("autoupdate", true) || Math.abs(now - p.getLong("checked", 0)) < 6 * 3600_000L)) return;
        working = true;
        if (!quiet) toast(a, "Checking for updates…");
        new Thread(() -> {
            try {
                JSONObject o = new JSONObject(new String(get(BASE + "update.json", 200_000), StandardCharsets.UTF_8));
                p.edit().putLong("checked", now).apply();
                boolean newer = o.getLong("versionCode") > info(a).getLongVersionCode();
                WatchService.log("Update check: newest is " + o.getString("versionName") + (newer ? " (new)" : ""));
                a.runOnUiThread(() -> { if (newer) offer(a, o); else if (!quiet) toast(a, "You have the newest version"); });
            } catch (Exception e) {
                WatchService.log("! Update check failed: " + e);
                if (!quiet) toast(a, "Could not check for updates: " + e.getMessage());
            } finally { working = false; }
        }).start();
    }
    private static void offer(Activity a, JSONObject o) {
        if (a.isFinishing() || a.isDestroyed()) return;
        new AlertDialog.Builder(a).setTitle("Watch9 v" + o.optString("versionName") + " is available").setMessage(o.optString("notes"))
                .setPositiveButton("Update", (d, i) -> install(a, o)).setNegativeButton("Later", null).show();
    }
    private static void install(Activity a, JSONObject o) {
        if (working) return;
        working = true;
        toast(a, "Downloading the update…");
        Context c = a.getApplicationContext();
        new Thread(() -> {
            File f = new File(c.getCacheDir(), "update.apk");
            try {
                byte[] apk = get(BASE + "Watch9.apk", 60_000_000);
                StringBuilder h = new StringBuilder();
                for (byte b : MessageDigest.getInstance("SHA-256").digest(apk)) h.append(String.format("%02x", b & 255));
                if (!h.toString().equalsIgnoreCase(o.getString("sha256"))) throw new IOException("the download is damaged");
                Files.write(f.toPath(), apk);
                PackageInstaller pi = c.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                sp.setAppPackageName(c.getPackageName());
                int id = pi.createSession(sp);
                try (PackageInstaller.Session s = pi.openSession(id)) {
                    try (OutputStream out = s.openWrite("app", 0, apk.length)) { out.write(apk); s.fsync(out); }
                    int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Result.class).setAction(ACTION), fl).getIntentSender());
                }
                WatchService.log("Update downloaded, asking Android to install it");
            } catch (Exception e) {
                WatchService.log("! Update failed: " + e);
                toast(a, "Update failed: " + e.getMessage());
            } finally { f.delete(); working = false; }
        }).start();
    }
    private static byte[] get(String url, int max) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();   // follows GitHub's https redirects
        h.setConnectTimeout(15_000); h.setReadTimeout(30_000); h.setUseCaches(false);
        try {
            if (h.getResponseCode() != 200) throw new IOException("GitHub answered " + h.getResponseCode());
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            try (InputStream in = h.getInputStream()) {
                byte[] b = new byte[32768];
                for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > max) throw new IOException("the file is too big"); }
            }
            return o.toByteArray();
        } finally { h.disconnect(); }
    }
    private static void toast(Activity a, String s) { a.runOnUiThread(() -> android.widget.Toast.makeText(a, s, android.widget.Toast.LENGTH_LONG).show()); }

    public static class Result extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } else if (st != PackageInstaller.STATUS_SUCCESS) {
                String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                WatchService.log("! Install did not finish: " + m);
                android.widget.Toast.makeText(c, "Update not installed: " + m, android.widget.Toast.LENGTH_LONG).show();
            }
        }
    }
    private Updater() {}
}
