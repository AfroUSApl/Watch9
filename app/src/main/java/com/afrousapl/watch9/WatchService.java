package com.afrousapl.watch9;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.os.*;
import android.telecom.TelecomManager;
import java.time.LocalDate;
import java.util.*;

/** Keeps the Bluetooth connection open and talks to the watch. All work runs on the main thread. */
@SuppressLint("MissingPermission")
public class WatchService extends Service {
    static final String CONNECT = "connect", DISCONNECT = "disconnect", STOP_RING = "stopring";
    static final UUID SERVICE = UUID.fromString("000001ff-3c17-d293-8e48-14fe2e4da212"), WRITE = UUID.fromString("0000ff02-0000-1000-8000-00805f9b34fb"),
            NOTIFY = UUID.fromString("0000ff03-0000-1000-8000-00805f9b34fb"), CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    static final Handler ui = new Handler(Looper.getMainLooper());
    static final Map<String, String> info = new LinkedHashMap<>(), features = new LinkedHashMap<>();
    static String status = "Not connected";
    static boolean ready;
    interface FaceProgress { void at(int percent, String text); }
    static FaceProgress faceListener;      // percent below 0 = not running
    static int[] screen;                   // {width, height, preview width, preview height}
    static long steps, metres, kcal;
    static int heart, oxygen;
    static int[][] alarms;                 // null until the watch has sent them
    static int[] sit, drink, wrist;        // {on, minutes, start hour, start minute, end hour, end minute}
    static int[] medicine;                 // {on, days, three times of hour and minute}
    static Runnable listener;
    private static WatchService self;

    private BluetoothGatt gatt;
    private BluetoothGattCharacteristic tx;
    private final ArrayDeque<byte[]> queue = new ArrayDeque<>();
    private boolean busy, wanted;
    private int fails;
    private final Proto.Reader reader = new Proto.Reader();
    private Ringtone ring;
    private int mtu = 23, faceTries, facePercent;
    private long faceSince;
    private Transfer transfer;             // null while a face waits for another start
    private android.os.PowerManager.WakeLock awake;
    private byte[] face;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("watch9", MODE_PRIVATE); }
    static void start(Context c, String action) {
        try { c.startForegroundService(new Intent(c, WatchService.class).setAction(action)); }
        catch (Exception e) { log("! Could not start: " + e.getMessage()); }
    }
    static void log(String s) {
        AppLog.add(s);
        ui.post(WatchService::changed);
    }
    static String list(Map<String, String> m) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) b.append(b.length() == 0 ? "" : "\n").append(e.getKey()).append(": ").append(e.getValue());
        return b.toString();
    }
    static String summary(Context c) {
        return "Watch9 v" + Updater.versionName(c) + " on " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\nStatus: " + status + "\n" + list(info) + "\nToday: " + steps + " steps, " + metres + " m, " + kcal + " kcal, heart rate " + heart + ", oxygen " + oxygen
                + "\nSettings: sit " + Arrays.toString(sit) + ", drink " + Arrays.toString(drink) + ", wrist " + Arrays.toString(wrist) + ", alarms " + Arrays.deepToString(alarms) + "\n\n" + list(features);
    }
    private static void changed() { if (listener != null) listener.run(); }
    static void push(int type, String title, String text, String app) {
        ui.post(() -> {
            if (self == null || !ready) { log("Not sent (watch not connected): " + app); return; }
            self.send(Proto.notification(type, title, text), "notification from " + app, false);
        });
    }
    static void command(byte[] f, String name) { ui.post(() -> { if (self != null && ready) self.send(f, name, true); else log("Watch is not connected"); }); }
    /** For private things: the log gets the name only. */
    static void secret(byte[] f, String name) { ui.post(() -> { if (self != null && ready) self.send(f, name, false); else log("Watch is not connected"); }); }
    static boolean sendingFace() { return self != null && self.face != null; }
    static Context pretend;                // screenshot test only: there is no watch, so every face arrives
    private History.Draft draft;           // kept in the list of sent faces once the watch has it
    private static void arrived(Context c, History.Draft d) {
        if (d != null) new Thread(() -> { try { History.keep(c, d); log("Kept in Sent faces: " + d.info.optString("name")); } catch (Exception e) { log("! Could not keep the sent face: " + e); } }).start();
    }
    private void channels() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("link", L.t("Watch connection"), NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("find", L.t("Find my phone"), NotificationManager.IMPORTANCE_HIGH));
    }
    /** The language was changed: write the notification again. */
    static void renamed() { ui.post(() -> { if (self != null) { self.channels(); self.set(status); } }); }
    static void sendFace(byte[] f, History.Draft d) { ui.post(() -> { if (pretend != null) { arrived(pretend, d); tell(100, "Done! The new face is on the watch."); } else if (self != null && ready) self.faceBegin(f, d); else tell(-1, "The watch is not connected"); }); }
    private static void tell(int percent, String s) { if (percent < 0 || percent == 100) log((percent < 0 ? "! " : "") + "Watch face: " + s); if (faceListener != null) faceListener.at(percent, s); }
    static void refresh() {
        command(Proto.read(Proto.BATTERY), "read battery");
        command(Proto.read(Proto.TODAY), "read today");
        command(Proto.read(Proto.STEPS_DAY), "read steps by hour");
        command(Proto.read(Proto.HR_DAY), "read heart rate day");
        command(Proto.read(Proto.OX_DAY), "read blood oxygen day");
        command(Proto.read(Proto.SLEEP), "read sleep");
    }
    static void syncTime() {
        long now = System.currentTimeMillis();
        command(Proto.time(now, TimeZone.getDefault().getOffset(now)), "set time");
    }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        self = this;
        Health.prune(this);
        channels();
        IntentFilter f = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED); f.addAction(Intent.ACTION_TIME_CHANGED);
        registerReceiver(system, f);
        ui.postDelayed(poll, 30 * 60_000);
    }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null || i.getAction() == null ? CONNECT : i.getAction();
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            log("! Bluetooth permission is missing");
            try { startForeground(1, note()); } catch (Exception e) { log(e.toString()); }
            stopSelf(); return START_NOT_STICKY;
        }
        try { startForeground(1, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE); }
        catch (Exception e) { log("! Background service refused: " + e.getMessage()); stopSelf(); return START_NOT_STICKY; }
        if (a.equals(STOP_RING)) { stopRing(); return START_STICKY; }
        if (a.equals(DISCONNECT)) { wanted = false; prefs(this).edit().putBoolean("on", false).apply(); close(); set("Not connected"); log("Disconnected by you"); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return START_NOT_STICKY; }
        wanted = true; prefs(this).edit().putBoolean("on", true).apply(); fails = 0; close(); ui.removeCallbacks(retry); connect(false);
        return START_STICKY;
    }
    @Override public void onDestroy() { wanted = false; close(); stopRing(); ui.removeCallbacks(retry); ui.removeCallbacks(poll); unregisterReceiver(system); self = null; }

    private final BroadcastReceiver system = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (!BluetoothAdapter.ACTION_STATE_CHANGED.equals(i.getAction())) { if (ready) syncTime(); return; }
            int s = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0);
            if (s == BluetoothAdapter.STATE_ON && wanted) { fails = 0; connect(false); }
            if (s == BluetoothAdapter.STATE_OFF) { close(); set("Bluetooth is off"); }
        }
    };
    private final Runnable retry = () -> connect(true);
    private final Runnable poll = new Runnable() { @Override public void run() { if (ready) { refresh(); Weather.update(WatchService.this, false); } ui.postDelayed(this, 30 * 60_000); } };
    private final Runnable setupTimeout = () -> { if (!ready && gatt != null) { log("! Setup took too long, trying again"); lost(); } };
    private final Runnable writeTimeout = () -> { log("! no write confirmation"); busy = false; next(); };
    private final Runnable dropPartial = () -> { if (reader.pending()) { log("! incomplete reply dropped"); reader.reset(); } };

    private void connect(boolean waitForIt) {
        String mac = prefs(this).getString("mac", null);
        BluetoothManager bm = getSystemService(BluetoothManager.class);
        BluetoothAdapter ad = bm.getAdapter();
        if (mac == null || !wanted || gatt != null) return;
        if (ad == null || !ad.isEnabled()) { set("Bluetooth is off"); return; }
        set(waitForIt ? "Waiting for the watch…" : "Connecting…");
        log("Connecting to " + mac + (waitForIt ? " (waiting mode)" : ""));
        gatt = ad.getRemoteDevice(mac).connectGatt(this, waitForIt, cb, BluetoothDevice.TRANSPORT_LE);
        if (!waitForIt) ui.postDelayed(setupTimeout, 35_000);
    }
    private void close() {
        if (face != null) faceStop(-1, transfer != null && transfer.allSent() ? "The connection was lost at the very end. Look at the watch: the face may be there already. If not, try again." : "The connection was lost. Try again; the watch keeps its old faces.");
        ui.removeCallbacks(setupTimeout); ui.removeCallbacks(writeTimeout); ui.removeCallbacks(dropPartial);
        queue.clear(); busy = false; ready = false; tx = null; reader.reset();
        if (gatt != null) { try { gatt.disconnect(); gatt.close(); } catch (Exception ignored) {} gatt = null; }
    }
    private void lost() {
        close();
        if (!wanted) { set("Not connected"); return; }
        fails++;
        set("Connection lost, reconnecting…");
        ui.removeCallbacks(retry);
        ui.postDelayed(retry, Math.min(60, 3 * fails) * 1000L);
    }
    private void set(String s) {
        status = s;
        getSystemService(NotificationManager.class).notify(1, note());
        changed();
    }
    private Notification note() {
        String bat = info.get("Battery");
        return new Notification.Builder(this, "link").setSmallIcon(R.drawable.ic_watch).setContentTitle("Watch9").setOngoing(true).setOnlyAlertOnce(true)
                .setContentText(L.t(status) + (ready && bat != null ? " · " + bat : ""))
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build();
    }

    private void on(BluetoothGatt g, Runnable r) { ui.post(() -> { if (g == gatt) r.run(); }); }
    private final BluetoothGattCallback cb = new BluetoothGattCallback() {
        @Override public void onConnectionStateChange(BluetoothGatt g, int st, int state) {
            on(g, () -> {
                log("Bluetooth status=" + st + " state=" + state);
                if (state == BluetoothProfile.STATE_CONNECTED && st == BluetoothGatt.GATT_SUCCESS) {
                    ui.removeCallbacks(setupTimeout); ui.postDelayed(setupTimeout, 35_000);
                    set("Connected, setting up…");
                    if (!g.requestMtu(247)) g.discoverServices();
                } else lost();
            });
        }
        @Override public void onMtuChanged(BluetoothGatt g, int mtu, int st) { on(g, () -> { WatchService.this.mtu = mtu; log("MTU " + mtu); if (tx == null) g.discoverServices(); }); }
        @Override public void onServicesDiscovered(BluetoothGatt g, int st) {
            on(g, () -> {
                for (BluetoothGattService s : g.getServices()) {
                    StringBuilder b = new StringBuilder("service " + s.getUuid() + " :");
                    for (BluetoothGattCharacteristic c : s.getCharacteristics()) b.append(' ').append(c.getUuid().toString(), 4, 8).append("/0x").append(Integer.toHexString(c.getProperties()));
                    log(b.toString());
                }
                BluetoothGattService s = g.getService(SERVICE);
                BluetoothGattCharacteristic n = s == null ? null : s.getCharacteristic(NOTIFY);
                tx = s == null ? null : s.getCharacteristic(WRITE);
                if (n == null || tx == null) { log("! The expected watch service was not found"); wanted = false; close(); set("This watch is not supported"); return; }
                tx.setWriteType((tx.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                        ? BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT : BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
                g.setCharacteristicNotification(n, true);
                BluetoothGattDescriptor d = n.getDescriptor(CCCD);
                if (d == null) { online(); return; }
                d.setValue((n.getProperties() & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                        ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE);
                // Seen on the Note 20 Ultra: a second MTU answer right after this list swallowed the request below, and it took 3 minutes to connect. So wait for it, and do not wait 35 s for an answer.
                ui.postDelayed(() -> {
                    if (g != gatt || ready) return;
                    if (!g.writeDescriptor(d)) { log("! Could not turn on replies"); lost(); return; }
                    ui.removeCallbacks(setupTimeout); ui.postDelayed(setupTimeout, 10_000);
                }, 800);
            });
        }
        @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int st) {
            on(g, () -> { if (st == BluetoothGatt.GATT_SUCCESS) online(); else { log("! Could not turn on replies, status " + st); lost(); } });
        }
        @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int st) {
            on(g, () -> { ui.removeCallbacks(writeTimeout); if (st != 0) log("! write status " + st); ui.postDelayed(() -> { if (g == gatt) { busy = false; next(); } }, face != null ? 20 : 120); });
        }
        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            byte[] v = c.getValue().clone();
            on(g, () -> {
                log(v.length > 1 && v[1] == Proto.WOMEN ? "< cycle reminder answer" : "< " + Proto.hex(v));
                for (Proto.Frame f : reader.add(v)) handle(f);
                ui.removeCallbacks(dropPartial); if (reader.pending()) ui.postDelayed(dropPartial, 2000);
            });
        }
    };
    private void online() {
        if (ready) return;
        ui.removeCallbacks(setupTimeout);
        ready = true; fails = 0; set("Connected"); log("Ready");
        syncTime();
        command(Proto.read(Proto.FIRMWARE), "read firmware");
        command(Proto.read(Proto.UI), "read UI version");
        command(Proto.read(Proto.PRODUCT), "read hardware code");
        command(Proto.write(Proto.PHONE_TYPE, 2), "phone type Android");
        command(Proto.read(Proto.FEATURES), "read features");
        command(Proto.read(Proto.CONFIG), "read watch settings");
        command(Proto.readAlarms(), "read alarms");
        refresh();
        Weather.update(this, false);
    }
    private void send(byte[] f, String name, boolean showBytes) {
        if (face != null) return;   // nothing else while a face is being sent
        if (queue.size() > 40) queue.poll();
        log("> " + name + (showBytes ? "  " + Proto.hex(f) : " (" + f.length + " bytes)"));   // message text stays out of the log
        queue.add(f); next();
    }
    private void next() {
        if (busy || !ready || gatt == null) return;
        byte[] f;
        Transfer t = transfer;
        boolean part = t != null && t.started();
        if (part) {
            f = t.next(SystemClock.elapsedRealtime());
            if (f == null) return;
            int pc = t.percent();
            if (t.allSent()) tell(99, "Waiting for the watch. An older phone can need another minute…");
            else if (pc != facePercent) { facePercent = pc; if (pc % 10 == 0) log("Watch face " + pc + "%"); tell(pc, "Sending " + pc + "%"); }
        } else { if (queue.isEmpty()) return; f = queue.poll(); }
        busy = true;
        tx.setValue(f);
        ui.postDelayed(writeTimeout, 5000);
        if (!gatt.writeCharacteristic(tx)) { ui.removeCallbacks(writeTimeout); log("! write refused by Android"); if (part) t.refused(); else if (face != null) queue.add(f); ui.postDelayed(() -> { busy = false; next(); }, 500); }
    }

    // ---- watch face: start, wait for the watch, send numbered packets, then wait for its verdict
    private final Runnable faceTick = new Runnable() { @Override public void run() {   // the rules are in Transfer
        if (face == null || transfer == null) return;
        faceStep(transfer.tick(SystemClock.elapsedRealtime()));
        if (face != null && transfer != null) { next(); ui.postDelayed(this, 500); }
    } };
    private final Runnable faceStart = () -> {
        if (face == null || gatt == null) return;
        transfer = new Transfer(face, SystemClock.elapsedRealtime()); facePercent = 0;
        tell(0, "Asking the watch…");
        byte[] s = Proto.faceStart(face);
        log("> watch face start, " + transfer.packets + " packets  " + Proto.hex(s));
        queue.add(s); next();
        ui.postDelayed(faceTick, 500);
    };
    private void faceStep(int result) {
        Transfer t = transfer;
        if (result == Transfer.DONE) { faceStop(100, "Done! The new face is on the watch."); return; }
        if (result == Transfer.AGAIN && faceTries++ < 2) {
            log("! " + t.why + " Starting again");
            transfer = null; queue.clear(); ui.removeCallbacks(faceTick);
            tell(0, "The watch stopped waiting. Starting again…");
            ui.postDelayed(faceStart, 2000);
        } else if (result != Transfer.RUN) {
            boolean perhaps = t.allSent() && draft != null;   // everything went out, only the last answer is missing
            if (perhaps) arrived(this, draft);
            faceStop(-1, t.why + (perhaps ? " It is kept in Sent faces, so you can send it again from there." : ""));
        }
    }
    private void faceBegin(byte[] f, History.Draft d) {
        if (face != null) return;
        if (mtu < 240) { tell(-1, "This phone's Bluetooth packets are too small (" + mtu + ")"); return; }
        String b = info.get("Battery");
        if (b == null || Integer.parseInt(b.replace("%", "")) < 30) { tell(-1, "Charge the watch to at least 30% first"); return; }
        queue.clear(); draft = d; face = f; faceTries = 0; faceSince = SystemClock.elapsedRealtime();
        gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH);   // the watch gives up after 3 s of silence, so be quick and do not sleep
        if (awake == null) { awake = getSystemService(android.os.PowerManager.class).newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "watch9:face"); awake.setReferenceCounted(false); }
        awake.acquire(15 * 60_000);
        faceStart.run();
    }
    private void faceStop(int percent, String s) {
        if (face == null) return;
        boolean started = transfer != null && transfer.started();
        log("Watch face took " + (SystemClock.elapsedRealtime() - faceSince) / 1000 + " s" + (transfer == null ? "" : ", " + transfer.lost() + " packets asked again"));
        if (percent == 100) arrived(this, draft);
        draft = null; face = null; transfer = null;
        ui.removeCallbacks(faceTick); ui.removeCallbacks(faceStart);
        if (awake != null && awake.isHeld()) awake.release();
        if (gatt != null) gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_BALANCED);
        queue.clear();
        if (started && ready) send(Proto.write(Proto.FACE_END, 5), "watch face end", true);
        tell(percent, s);
    }
    private void faceReply(int cmd, byte[] p) {
        if (face == null || transfer == null) return;
        faceStep(transfer.reply(cmd, p, SystemClock.elapsedRealtime()));
        next();
    }

    private void handle(Proto.Frame f) {
        byte[] p = f.data;
        int n = p.length;
        if (n == 0) return;
        switch (f.cmd) {
            case Proto.FIRMWARE: info.put("Firmware", Proto.text(p)); break;
            case Proto.PRODUCT: info.put("Hardware code", Proto.hex(p).replace(" ", "")); break;
            case Proto.UI: info.put("UI version", Proto.text(p)); break;
            case Proto.BATTERY: info.put("Battery", Proto.u8(p, 0) + "%"); set(status); break;
            case Proto.HR_LIVE: heart = Proto.u8(p, 0); break;
            case Proto.TODAY:
                if (n < 16) break;
                steps = Proto.u32(p, 0); kcal = Proto.u32(p, 4) / 10; metres = Proto.u32(p, 8) / 10;
                if (p[12] != 0) heart = Proto.u8(p, 12);
                if (p[13] != 0) oxygen = Proto.u8(p, 13);
                break;
            case Proto.FEATURES:
                if (n < 20) break;
                features.clear();
                screen = new int[]{Proto.u16(p, 2), Proto.u16(p, 0), Proto.u16(p, 6), Proto.u16(p, 4)};
                features.put("Screen", Proto.u16(p, 2) + " × " + Proto.u16(p, 0));
                for (int i = 0; i < Proto.FEATURE_BYTE.length; i++) if (Proto.FEATURE_BYTE[i] < n) features.put(Proto.FEATURE_NAME[i], p[Proto.FEATURE_BYTE[i]] != 0 ? "Yes" : "No");
                break;
            case Proto.HR_DAY: slots(Health.HR, p); break;
            case Proto.OX_DAY: slots(Health.OX, p); break;
            case Proto.STEPS_DAY:
                if (n < 96) break;
                int[] h = new int[24];
                for (int i = 0; i < 24; i++) h[i] = Proto.u16(p, 4 * i);
                Health.merge(this, Health.STEPS, LocalDate.now(), h); break;
            case Proto.SLEEP:
                int[] s = Proto.sleep(p);
                if (s == null) { log(n > 1 ? "! Sleep data not understood" : "No sleep data yet"); break; }
                Health.put(this, Health.SLEEP, LocalDate.ofEpochDay((s[1] & 0xFFFFFFFFL) / 86400), s); break;
            case Proto.ALARMS: int[][] a = Proto.parseAlarms(p); if (a != null) alarms = a; break;
            case Proto.CONFIG:
                if (n < 118) { log("! Watch settings reply is shorter than expected (" + n + ")"); break; }
                sit = part(p, 88); drink = part(p, 96); wrist = part(p, 112);
                if (n > 131) { int[] d = new int[8]; for (int i = 0; i < 8; i++) d[i] = Proto.u8(p, 124 + i); medicine = d[2] > 23 || d[4] > 23 || d[6] > 23 || d[3] > 59 || d[5] > 59 || d[7] > 59 ? null : d;
                    if (medicine != null && medicine[0] == 1 && Proto.fillMedicine(medicine)) command(Proto.medicine(medicine), "medicine reminder without the extra one at 00:00"); }
                break;
            case Proto.WEATHER_NOW: Weather.update(this, false); break;
            case Proto.FIND_PHONE: if (p[0] == 1) startRing(); else stopRing(); break;
            case Proto.FACE_START: case Proto.FACE_DATA: case Proto.FACE_END: faceReply(f.cmd, p); break;
            case Proto.CAMERA: camera(this, p[0]); break;
            case Proto.CALL: log("Watch call button " + p[0]); if (p[0] == 0) reject(); break;
            default: break;
        }
        changed();
    }
    /** From the watch: 2 its camera screen was opened, 1 the button was pressed, 0 it was closed. */
    static void camera(Context c, int what) {
        log("Watch camera: " + (what == 1 ? "take a photo" : what == 2 ? "opened" : what == 0 ? "closed" : "code " + what));
        CameraActivity a = CameraActivity.open;
        if (what == 1 && a != null) a.shoot();
        else if (what == 0 && a != null) a.finish();
        else if ((what == 1 || what == 2) && a == null) {
            if (listener != null) { c.startActivity(new Intent(c, CameraActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
            // Android does not let an app in the background open a screen by itself.
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("camera", L.t("Camera from the watch"), NotificationManager.IMPORTANCE_HIGH));
            nm.notify(4, new Notification.Builder(c, "camera").setSmallIcon(R.drawable.ic_watch).setContentTitle(L.t("Camera opened on your watch")).setContentText(L.t("Tap to open the camera here")).setAutoCancel(true).setTimeoutAfter(120_000)
                    .setContentIntent(PendingIntent.getActivity(c, 4, new Intent(c, CameraActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
        }
    }
    static void cancelCameraNote(Context c) { c.getSystemService(NotificationManager.class).cancel(4); }
    private void slots(String kind, byte[] p) {
        if (p.length != 48) return;
        int[] v = new int[48];
        for (int i = 0; i < 48; i++) v[i] = p[i] & 255;
        Health.merge(this, kind, LocalDate.now(), v);
    }
    private static int[] part(byte[] p, int at) {
        int[] v = new int[6];
        for (int i = 0; i < 6; i++) v[i] = p[at + i] & 255;
        return v[2] > 23 || v[3] > 59 || v[4] > 23 || v[5] > 59 ? null : v;
    }
    private void reject() {
        if (!prefs(this).getBoolean("reject", false) || checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) return;
        try { log(getSystemService(TelecomManager.class).endCall() ? "Call rejected on the phone" : "No phone call to reject"); }
        catch (Exception e) { log("! Could not reject the call: " + e.getMessage()); }
    }
    private final Runnable ringEnd = this::stopRing;
    private void startRing() {
        stopRing();
        log("The watch is looking for this phone");
        ring = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
        if (ring != null) { ring.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()); ring.play(); }
        PendingIntent stop = PendingIntent.getForegroundService(this, 2, new Intent(this, WatchService.class).setAction(STOP_RING), PendingIntent.FLAG_IMMUTABLE);
        getSystemService(NotificationManager.class).notify(2, new Notification.Builder(this, "find").setSmallIcon(R.drawable.ic_watch)
                .setContentTitle(L.t("Your watch is looking for this phone")).setContentText(L.t("Tap to stop the sound")).setContentIntent(stop).setDeleteIntent(stop).setAutoCancel(true).build());
        ui.postDelayed(ringEnd, 20_000);
    }
    private void stopRing() {
        ui.removeCallbacks(ringEnd);
        if (ring != null) { ring.stop(); ring = null; }
        getSystemService(NotificationManager.class).cancel(2);
    }
}
