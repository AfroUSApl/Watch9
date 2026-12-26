package com.afrousapl.watch9reader;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Reads what the watch says about its firmware storage, and shows it. It never writes: there is no call in this app that could change the watch,
 * and the build fails if one is added (see .github/workflows/reader.yml). */
@SuppressWarnings("MissingPermission")
public class MainActivity extends Activity {
    private static final UUID UPDATE = UUID.fromString("0000d0ff-3c17-d293-8e48-14fe2e4da212"), TRANSFER = UUID.fromString("00006287-3c17-d293-8e48-14fe2e4da212");
    private static UUID std(String s) { return UUID.fromString("0000" + s + "-0000-1000-8000-00805f9b34fb"); }
    /** The only entries that are read. ffd2 is left out, because it holds the watch's address. ffd1, ffd8 and fff2 start or control an update and are never touched. */
    private static final String[][] READ = {{"1800", "2a00", "Name"}, {"180f", "2a19", "Battery"}, {"", "fff1", "Update information"}, {"", "ffe0", "Versions of the firmware parts"},
            {"", "ffd4", "App version"}, {"", "ffd3", "System patch version"}, {"", "ffd5", "Patch extension version"}, {"", "fff3", "Extra information"}};

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Map<String, byte[]> got = new LinkedHashMap<>();
    private final Map<String, String> failed = new LinkedHashMap<>();
    private final Map<String, String> services = new LinkedHashMap<>();
    private LinearLayout page; private TextView state, verdict, details; private View verdictCard, detailsCard; private Button find;
    private BluetoothGatt gatt; private BluetoothLeScanner scanner; private AlertDialog dialog; private int step; private boolean asked;
    private int ink, mute, card, accent, back;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        ink = dark ? 0xFFE8EDEA : 0xFF1C2320; mute = dark ? 0xFF9AA69F : 0xFF5D6862; card = dark ? 0xFF1B211E : 0xFFFFFFFF; accent = dark ? 0xFF4CC79C : 0xFF0B6B50; back = dark ? 0xFF101412 : 0xFFF3F4F2;
        page = new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL); page.setPadding(dp(12), dp(8), dp(12), dp(24));
        ScrollView s = new ScrollView(this); s.addView(page); s.setBackgroundColor(back); setContentView(s);
        getWindow().setStatusBarColor(back); getWindow().setNavigationBarColor(back);
        if (!dark) s.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        LinearLayout c = section("Watch9 EPROM Reader");
        text(c, "Shows which chip the watch has, and whether it keeps two copies of its firmware.\n\nIt only reads. It cannot change the watch, and it does not copy the firmware out of it.", 15, mute);
        state = text(c, "Keep the watch next to the phone.", 15, ink); state.setPadding(0, dp(12), 0, dp(4));
        find = button(c, "Find my watch", v -> start());
        c = section("Result"); verdictCard = c; verdict = text(c, "", 16, ink); c.setVisibility(View.GONE);
        c = section("Details"); detailsCard = c; details = text(c, "", 13, ink); details.setTypeface(Typeface.MONOSPACE); details.setTextIsSelectable(true); c.setVisibility(View.GONE);
        LinearLayout r = new LinearLayout(this); r.setPadding(0, dp(10), 0, 0); c.addView(r);
        button(r, "Copy result", v -> { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Watch9 EPROM Reader", report())); Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show(); }).setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        button(r, "Share", v -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report()), "Share result"))).setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0 && getIntent().hasExtra("demo")) {   // screenshot test only
            got.put("2a00", "Watch 9".getBytes()); got.put("fff1", getIntent().getIntExtra("demo", 2) == 2 ? new byte[]{9, 1, 0, 1, 0, 16, 0, 0, 0x57, 0x05, 0, 0} : new byte[]{9, 1, 0, 1, 0, 16, 0, 0, (byte) 0xFF, 0x0F, 0, 0}); failed.put("fff3", "not offered by this watch"); show("Done. This is test data.");
        }
    }
    private String[] needed() { return Build.VERSION.SDK_INT >= 31 ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT} : new String[]{Manifest.permission.ACCESS_FINE_LOCATION}; }
    private void start() {
        for (String p : needed()) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
            if (asked) say("Allow Nearby devices for this app in the phone's settings, then try again.");
            asked = true; requestPermissions(needed(), 1); return;
        }
        BluetoothManager m = getSystemService(BluetoothManager.class); BluetoothAdapter a = m.getAdapter();
        if (a == null || !a.isEnabled()) { say("Turn on Bluetooth first."); return; }
        close(); stop();
        List<BluetoothDevice> found = new ArrayList<>(); ArrayAdapter<String> names = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1);
        for (BluetoothDevice d : m.getConnectedDevices(BluetoothProfile.GATT)) add(found, names, d, "connected now");          // a watch that Watch9 holds does not show up in a search
        for (BluetoothDevice d : a.getBondedDevices()) if (d.getType() != BluetoothDevice.DEVICE_TYPE_CLASSIC) add(found, names, d, "paired");
        ScanCallback cb = new ScanCallback() {
            @Override public void onScanResult(int t, ScanResult r) { String n = r.getDevice().getName(); if (n != null) add(found, names, r.getDevice(), r.getRssi() + " dBm"); }
            @Override public void onScanFailed(int e) { say("The search failed, code " + e + "."); }
        };
        scanner = a.getBluetoothLeScanner();
        if (scanner != null) scanner.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), cb);
        BluetoothLeScanner mine = scanner; Runnable end = () -> { try { if (mine != null) mine.stopScan(cb); } catch (RuntimeException ignored) {} };
        ui.postDelayed(end, 20_000);
        dialog = new AlertDialog.Builder(this).setTitle("Choose your watch").setAdapter(names, (d, i) -> connect(found.get(i))).setNegativeButton("Cancel", null).setOnDismissListener(d -> { ui.removeCallbacks(end); end.run(); }).show();
    }
    private static void add(List<BluetoothDevice> l, ArrayAdapter<String> names, BluetoothDevice d, String more) { if (l.contains(d)) return; l.add(d); names.add((d.getName() == null ? "Without a name" : d.getName()) + "\n" + more); }
    @Override public void onRequestPermissionsResult(int q, String[] p, int[] r) { for (int x : r) if (x != PackageManager.PERMISSION_GRANTED) { say("The app needs this permission to reach the watch."); return; } if (r.length > 0) start(); }

    private final Runnable late = () -> { close(); if (got.isEmpty()) say("The watch did not answer. Keep it next to the phone, disconnect it in Watch9 and try again."); else show("The watch stopped answering. This is what it said."); };
    private void connect(BluetoothDevice d) {
        got.clear(); failed.clear(); services.clear(); step = -1; verdictCard.setVisibility(View.GONE); detailsCard.setVisibility(View.GONE);
        say("Connecting…"); find.setEnabled(false); ui.postDelayed(late, 30_000);
        gatt = d.connectGatt(this, false, new BluetoothGattCallback() {
            @Override public void onConnectionStateChange(BluetoothGatt g, int st, int now) { on(g, () -> {
                if (now == BluetoothProfile.STATE_CONNECTED) { say("Connected, reading…"); g.discoverServices(); }
                else if (now == BluetoothProfile.STATE_DISCONNECTED) { close(); if (got.isEmpty()) say("No connection (code " + st + "). Disconnect the watch in Watch9 on every phone, then try again."); else show("The watch disconnected. This is what it said."); }
            }); }
            @Override public void onServicesDiscovered(BluetoothGatt g, int st) { on(g, () -> {
                for (BluetoothGattService s : g.getServices()) {
                    StringBuilder b = new StringBuilder();
                    for (BluetoothGattCharacteristic c : s.getCharacteristics()) b.append(b.length() == 0 ? "" : " ").append(c.getUuid().toString(), 4, 8).append("/").append(Integer.toHexString(c.getProperties()));
                    services.put(s.getUuid().toString().substring(4, 8), b.toString());
                }
                next(g);
            }); }
            @Override public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic c, int st) {
                byte[] v = c.getValue() == null ? new byte[0] : c.getValue().clone();
                on(g, () -> { String id = c.getUuid().toString().substring(4, 8); if (st == BluetoothGatt.GATT_SUCCESS) got.put(id, v); else failed.put(id, "refused, code " + st); next(g); });
            }
        }, BluetoothDevice.TRANSPORT_LE);
    }
    private void on(BluetoothGatt g, Runnable r) { ui.post(() -> { if (gatt == null || g == gatt) r.run(); }); }
    private void next(BluetoothGatt g) {
        while (++step < READ.length) {
            String[] w = READ[step];
            BluetoothGattService s = g.getService(w[0].isEmpty() ? UPDATE : std(w[0])); BluetoothGattCharacteristic c = s == null ? null : s.getCharacteristic(std(w[1]));
            if (c == null || (c.getProperties() & BluetoothGattCharacteristic.PROPERTY_READ) == 0) { failed.put(w[1], "not offered by this watch"); continue; }
            if (g.readCharacteristic(c)) return;
            failed.put(w[1], "the phone refused to ask");
        }
        close(); show("Done. The connection is closed.");
    }
    private void show(String s) {
        say(s); find.setText("Read again"); find.setEnabled(true);
        byte[] f = got.get("fff1");
        verdict.setText(f != null ? Info.read(f).verdict() : services.isEmpty() || services.containsKey("d0ff") ? "The watch did not give its update information." : "This watch has no Realtek update service, so it is a different kind of watch.");
        details.setText(body()); verdictCard.setVisibility(View.VISIBLE); detailsCard.setVisibility(View.VISIBLE);
    }
    private String body() {
        StringBuilder b = new StringBuilder();
        for (String[] w : READ) {
            byte[] v = got.get(w[1]); String t = Info.text(v);
            b.append(w[2]).append(" (").append(w[1]).append(")\n  ").append(v == null ? failed.getOrDefault(w[1], "not read") : v.length == 0 ? "empty" : w[1].equals("2a19") ? (v[0] & 255) + "%" : Info.hex(v) + (t.isEmpty() ? "" : "\n  \"" + t + "\"")).append("\n");
            if (w[1].equals("fff1") && v != null) for (String l : Info.read(v).lines) b.append("  ").append(l).append("\n");
        }
        if (!services.isEmpty()) { b.append("\nServices\n"); for (Map.Entry<String, String> e : services.entrySet()) b.append("  ").append(e.getKey()).append(": ").append(e.getValue()).append("\n"); }
        return b.toString().trim();
    }
    private String report() { return "Watch9 EPROM Reader 0.1 on " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\n" + verdict.getText().toString().split("\n")[0] + "\n\n" + body(); }
    private void say(String s) { state.setText(s); if (gatt == null) find.setEnabled(true); }
    private void stop() { if (dialog != null) { dialog.dismiss(); dialog = null; } }
    private void close() { ui.removeCallbacks(late); BluetoothGatt g = gatt; gatt = null; if (g != null) try { g.disconnect(); g.close(); } catch (RuntimeException ignored) {} }
    @Override protected void onDestroy() { stop(); close(); super.onDestroy(); }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private LinearLayout section(String title) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); GradientDrawable g = new GradientDrawable(); g.setColor(card); g.setCornerRadius(dp(18)); l.setBackground(g); l.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(12); page.addView(l, p);
        TextView t = text(l, title, 18, ink); t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, 0, 0, dp(6)); return l;
    }
    private TextView text(LinearLayout to, String s, int size, int color) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); to.addView(t, new LinearLayout.LayoutParams(-1, -2)); return t; }
    private Button button(LinearLayout to, String s, View.OnClickListener a) { Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(15); b.setOnClickListener(a); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent)); b.setTextColor(back); to.addView(b, new LinearLayout.LayoutParams(-1, -2)); return b; }
}
