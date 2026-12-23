package com.afrousapl.watch9;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

@SuppressLint({"MissingPermission", "SetTextI18n"})
public class MainActivity extends Activity {
    private int ink, mute, card, accent;
    private TextView status, readings, features, logView, access;
    private Button connect;
    private LinearLayout page;
    private boolean drawPending;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        ink = dark ? 0xFFE8EDEA : 0xFF1C2320; mute = dark ? 0xFF9AA69F : 0xFF5D6862; card = dark ? 0xFF1B211E : Color.WHITE; accent = dark ? 0xFF4CC79C : 0xFF0B6B50;
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(12), dp(4), dp(12), dp(32));
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(dark ? 0xFF121614 : 0xFFF4F5F3);
        sv.addView(page);
        setContentView(sv);

        LinearLayout c = section(null);
        status = text(c, "", 20, ink); status.setTypeface(Typeface.DEFAULT_BOLD);
        connect = button(row(c), "Connect", v -> toggle());
        button((LinearLayout) connect.getParent(), "Choose watch", v -> scan());

        readings = text(section("Today"), "", 16, ink);
        LinearLayout r = row((LinearLayout) readings.getParent());
        button(r, "Refresh", v -> WatchService.refresh());
        button(r, "Read history", v -> {
            WatchService.command(Proto.read(Proto.HR_DAY), "read heart rate day");
            WatchService.command(Proto.read(Proto.OX_DAY), "read blood oxygen day");
            WatchService.command(Proto.read(Proto.STEPS_DAY), "read steps by hour");
            WatchService.command(Proto.read(Proto.SLEEP), "read sleep");
        });

        c = section("Try it");
        r = row(c);
        button(r, "Find watch", v -> WatchService.command(Proto.write(Proto.FIND, 0), "find watch A"));
        button(r, "Find watch B", v -> WatchService.command(Proto.write(Proto.FIND, 1, 1), "find watch B"));
        r = row(c);
        button(r, "Set time", v -> WatchService.syncTime());
        button(r, "Test message", v -> WatchService.push(Proto.T_WHATSAPP, "Watch9", "Hello from our own app", "test"));
        button(r, "Test call", v -> WatchService.push(Proto.T_CALL, "Watch9", "Incoming call", "test call"));

        c = section("Notifications");
        access = text(c, "", 14, mute);
        toggle(c, "Send notifications to the watch", "forward");
        toggle(c, "Include incoming calls", "calls");
        r = row(c);
        button(r, "Notification access", v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        button(r, "Choose apps", v -> apps());
        button(row(c), "Allow running in background", v -> background());

        features = text(section("What the watch supports"), "", 15, ink);

        c = section("Log");
        r = row(c);
        button(r, "Copy", v -> { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Watch9 log", report())); toast("Log copied"); });
        button(r, "Share", v -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report()), "Share log")));
        button(r, "Clear", v -> WatchService.clearLog());
        logView = text(c, "", 12, mute); logView.setTypeface(Typeface.MONOSPACE); logView.setTextIsSelectable(true);

        if (b == null) {
            if (!allowed()) askPermissions();
            else if (WatchService.prefs(this).getString("mac", null) != null && WatchService.status.equals("Not connected")) WatchService.start(this, WatchService.CONNECT);
        }
    }
    @Override protected void onResume() { super.onResume(); WatchService.listener = this::later; draw(); }
    @Override protected void onPause() { super.onPause(); stopScan(); WatchService.listener = null; }

    private void later() { if (!drawPending) { drawPending = true; WatchService.ui.postDelayed(() -> { drawPending = false; draw(); }, 200); } }
    private void draw() {
        status.setText(WatchService.status);
        status.setTextColor(WatchService.ready ? accent : ink);
        connect.setText(active() ? "Disconnect" : "Connect");
        readings.setText(WatchService.info.isEmpty() ? "Connect the watch to see its readings." : list(WatchService.info));
        features.setText(WatchService.features.isEmpty() ? "The watch reports this after connecting." : list(WatchService.features));
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        access.setText(on != null && on.contains(getPackageName()) ? "Notification access is on" : "Notification access is off. Turn it on with the button below.");
        String[] l = WatchService.logText().split("\n");
        logView.setText(String.join("\n", Arrays.copyOfRange(l, Math.max(0, l.length - 60), l.length)));
    }
    private static boolean active() { return !WatchService.status.equals("Not connected") && !WatchService.status.startsWith("This watch"); }
    private static String list(Map<String, String> m) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) b.append(b.length() == 0 ? "" : "\n").append(e.getKey()).append(": ").append(e.getValue());
        return b.toString();
    }
    private String report() {
        String v = "?";
        try { v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) {}
        return "Watch9 v" + v + " on " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\nStatus: " + WatchService.status + "\n" + list(WatchService.info)
                + "\n\n" + list(WatchService.features) + "\n\n" + WatchService.logText();
    }
    private void toggle() {
        if (active()) WatchService.start(this, WatchService.DISCONNECT);
        else if (!allowed()) askPermissions();
        else if (WatchService.prefs(this).getString("mac", null) == null) scan();
        else WatchService.start(this, WatchService.CONNECT);
    }

    // ---- permissions
    private static String[] needed() {
        return Build.VERSION.SDK_INT >= 31 ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT} : new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }
    private boolean allowed() { for (String p : needed()) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false; return true; }
    private void askPermissions() {
        List<String> l = new ArrayList<>(Arrays.asList(needed()));
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS);
        requestPermissions(l.toArray(new String[0]), 1);
    }
    @Override public void onRequestPermissionsResult(int q, String[] p, int[] g) {
        if (g.length == 0) return;
        if (allowed()) scan(); else toast("Watch9 needs the Nearby devices permission to reach the watch");
    }
    private void background() {
        try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
    }

    // ---- finding the watch
    private ScanCallback scanning;
    private AlertDialog scanDialog;
    private void scan() {
        if (!allowed()) { askPermissions(); return; }
        BluetoothAdapter ad = getSystemService(BluetoothManager.class).getAdapter();
        if (ad == null || !ad.isEnabled()) { toast("Turn on Bluetooth first"); return; }
        stopScan();
        List<String> macs = new ArrayList<>();
        ArrayAdapter<String> names = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1);
        scanDialog = new AlertDialog.Builder(this).setTitle("Looking for watches…").setAdapter(names, (d, i) -> {
            WatchService.prefs(this).edit().putString("mac", macs.get(i)).apply();
            WatchService.log("Chosen: " + names.getItem(i).replace('\n', ' '));
            WatchService.info.clear(); WatchService.features.clear();
            stopScan(); WatchService.start(this, WatchService.CONNECT);
        }).setNegativeButton("Cancel", null).setOnDismissListener(d -> stopScan()).create();
        scanDialog.show();
        scanning = new ScanCallback() {
            @Override public void onScanResult(int t, ScanResult r) {
                String n = r.getScanRecord() == null ? null : r.getScanRecord().getDeviceName(), m = r.getDevice().getAddress();
                if (n == null) n = r.getDevice().getName();
                if (n == null || macs.contains(m)) return;
                boolean likely = n.toLowerCase(Locale.ROOT).contains("watch");
                macs.add(likely ? 0 : macs.size(), m);
                names.insert(n + "\n" + m + "   " + r.getRssi() + " dBm", likely ? 0 : names.getCount());
            }
            @Override public void onScanFailed(int e) { WatchService.log("Scan failed, code " + e); toast("Scan failed, code " + e); }
        };
        ad.getBluetoothLeScanner().startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanning);
        AlertDialog mine = scanDialog;
        WatchService.ui.postDelayed(() -> { if (mine == scanDialog && scanning != null) { stopScan(); mine.setTitle(macs.isEmpty() ? "No devices found" : "Choose your watch"); } }, 20_000);
    }
    private void stopScan() {
        if (scanning == null) return;
        try { BluetoothLeScanner s = getSystemService(BluetoothManager.class).getAdapter().getBluetoothLeScanner(); if (s != null) s.stopScan(scanning); } catch (Exception ignored) {}
        scanning = null;
    }
    private void apps() {
        SharedPreferences p = WatchService.prefs(this);
        String[] pk = p.getStringSet("seen", Collections.emptySet()).toArray(new String[0]);
        if (pk.length == 0) { toast("Apps appear here after they send their first notification"); return; }
        Set<String> blocked = new HashSet<>(p.getStringSet("blocked", Collections.emptySet()));
        boolean[] on = new boolean[pk.length];
        for (int i = 0; i < pk.length; i++) on[i] = !blocked.contains(pk[i]);
        new AlertDialog.Builder(this).setTitle("Send notifications from").setMultiChoiceItems(pk, on, (d, i, v) -> { if (v) blocked.remove(pk[i]); else blocked.add(pk[i]); })
                .setPositiveButton("Save", (d, i) -> p.edit().putStringSet("blocked", blocked).apply()).setNegativeButton("Cancel", null).show();
    }

    // ---- small view helpers
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private LinearLayout section(String title) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(); g.setColor(card); g.setCornerRadius(dp(12));
        l.setBackground(g); l.setPadding(dp(16), dp(14), dp(16), dp(12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(12);
        page.addView(l, p);
        if (title != null) { TextView t = text(l, title, 17, ink); t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, 0, 0, dp(6)); }
        return l;
    }
    private TextView text(LinearLayout to, String s, int size, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setLineSpacing(0, 1.15f);
        to.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }
    private LinearLayout row(LinearLayout to) { LinearLayout r = new LinearLayout(this); r.setPadding(0, dp(6), 0, 0); to.addView(r, new LinearLayout.LayoutParams(-1, -2)); return r; }
    private Button button(LinearLayout to, String s, View.OnClickListener a) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setOnClickListener(a);
        to.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        return b;
    }
    private void toggle(LinearLayout to, String s, String key) {
        Switch w = new Switch(this); w.setText(s); w.setTextSize(16); w.setTextColor(ink); w.setMinHeight(dp(48));
        w.setChecked(WatchService.prefs(this).getBoolean(key, true));
        w.setOnCheckedChangeListener((v, on) -> WatchService.prefs(this).edit().putBoolean(key, on).apply());
        to.addView(w, new LinearLayout.LayoutParams(-1, -2));
    }
}
