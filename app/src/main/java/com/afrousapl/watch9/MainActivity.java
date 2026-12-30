package com.afrousapl.watch9;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@SuppressLint({"MissingPermission", "SetTextI18n"})
public class MainActivity extends Base {
    private static final String[] TABS = {"Home", "Health", "Watch", "Faces", "Settings"}, DAYS = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
    private static final int WATCH = 2, REMINDERS = 5, WATCH_SETTINGS = 6, SETTINGS = 4, NOTICES = 7, CALLS = 8, WEATHER = 9, CONNECTION = 10, THEME = 11, BACKUP = 12, ABOUT = 13, LANGUAGE = 14, STORAGE = 15, SETUP = 16, HELP = 17;
    private static final String[] SUB = {"Reminders", "Watch settings", "Notifications", "Calls", "Weather", "Connection", "Theme", "Backup", "About the app", "Language", "Storage", "Permissions and setup", "Help"};   // from number 5: two opened from Watch, the others from Settings
    private static int parent(int n) { return n < 5 ? n : n <= WATCH_SETTINGS ? WATCH : SETTINGS; }
    private int ink, mute, card, accent, line, tab;
    private final ScrollView[] pages = new ScrollView[5 + SUB.length];
    private final LinearLayout[] tabs = new LinearLayout[5];
    private static final int[] ICONS = {R.drawable.ic_home, R.drawable.ic_heart, R.drawable.ic_watch, R.drawable.ic_faces, R.drawable.ic_tune};
    private static final String[] STORED = {"Downloaded faces", "Other faces in the app", "Sent faces", "Temporary files", "Log", "Settings and health readings", "All together", "Free on this phone"};
    private static final String[] MEANING = {"From the GitHub page in the app. You can download them again.", "Faces you added from .bin files, and the ready-made moving faces.", "Copies of the last " + History.MOST + " faces you sent to the watch, so you can send them again.", "Copies from the GitHub page, so that it opens faster. Safe to clear.", "What the app and the watch said to each other. It never grows much over 0.6 MB. You can clear it under About the app, Open log.", "Your choices in the app, and your steps, heart rate and sleep. The buttons below do not delete them."};
    private final TextView[] storageText = new TextView[STORED.length];
    private TextView storageOn;
    private Storage stored;
    private static final String STATS = "Sends the app version, Android version and phone model through Google Forms, once after installing and once after each update. No name, no ID, no location, no health readings.";
    private LinearLayout countBox;
    private Switch countSwitch;
    private RingView ring;
    private ChartView todayChart;
    private WeekView stepWeek, heartWeek, oxWeek, sleepWeek;
    private Button dayMode, weekMode;
    private boolean week;
    private LinearLayout page, alarmBox, fixBox;
    private String fixDrawn = "", setupDrawn = "";
    private LinearLayout setupBox, blockedBox;
    private TextView setupOn;
    private boolean withCycle;
    private TextView status, battery, distance, kcal, heart, oxygen, sleep, weather, day, stepSum, heartSum, oxSum, sleepSum, access, town, goalSet;
    private ChartView stepChart, heartChart, oxChart;
    private SleepView sleepChart;
    private Button connect;
    private Switch sitOn, drinkOn, wristOn, medOn, cycleOn;
    private TextView remindersOn, settingsOn, aboutOn, noticesOn, callsOn, weatherOn, linkOn, linkText, appOn, appText, sitText, drinkText, medText, cycleText, wristText;
    private LocalDate shown = LocalDate.now();
    private boolean drawPending, filling;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getActionBar() != null) { getActionBar().setDisplayHomeAsUpEnabled(true); getActionBar().hide(); }
        boolean dark = Ui.dark(this);
        ink = dark ? 0xFFE8EDEA : 0xFF1C2320; mute = dark ? 0xFF9AA69F : 0xFF5D6862; card = Ui.card(this); accent = Ui.accent(this); line = Ui.line(this);
        int back = Ui.back(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(back);
        getWindow().setStatusBarColor(back); getWindow().setNavigationBarColor(back);
        if (!dark) root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        FrameLayout body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout bar = new LinearLayout(this);
        GradientDrawable bg = new GradientDrawable(); bg.setColor(card); bg.setCornerRadius(dp(26));
        bar.setBackground(bg); bar.setElevation(dp(6)); bar.setPadding(dp(6), dp(6), dp(6), dp(6));
        for (int i = 0; i < pages.length; i++) {
            page = new LinearLayout(this);
            page.setOrientation(LinearLayout.VERTICAL);
            page.setPadding(dp(12), 0, dp(12), dp(20));
            pages[i] = new ScrollView(this);
            pages[i].addView(page);
            body.addView(pages[i], new FrameLayout.LayoutParams(-1, -1));
            if (i == 0) home(); else if (i == 1) health(); else if (i == 2) watch(); else if (i == 3) faces(); else if (i == 4) settings(); else if (i == REMINDERS) reminders(); else if (i == WATCH_SETTINGS) watchSettings();
            else if (i == NOTICES) notices(); else if (i == CALLS) calls(); else if (i == WEATHER) weatherPage(); else if (i == CONNECTION) connection(); else if (i == THEME) theme(); else if (i == BACKUP) backup(); else if (i == ABOUT) aboutApp(); else if (i == LANGUAGE) language(); else if (i == STORAGE) storage(); else if (i == SETUP) setup(); else help();
            if (i > 4) continue;
            int n = i;
            LinearLayout t = tabs[i] = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL); t.setGravity(Gravity.CENTER); t.setOnClickListener(v -> show(n)); t.setContentDescription(L.t(TABS[i]));
            ImageView im = new ImageView(this); im.setImageResource(ICONS[i]); t.addView(im, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView tx = new TextView(this); tx.setText(L.t(TABS[i])); tx.setTextSize(12); tx.setMaxLines(1); tx.setGravity(Gravity.CENTER); tx.setAutoSizeTextTypeUniformWithConfiguration(8, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP); tx.setPadding(dp(3), dp(2), dp(3), 0); t.addView(tx, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, dp(58), 1); tp.setMargins(dp(2), 0, dp(2), 0); bar.addView(t, tp);
        }
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2); bp.setMargins(dp(12), dp(6), dp(12), dp(10));
        root.addView(bar, bp);
        setContentView(root);
        boolean demo = (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0 && getIntent().hasExtra("demo");
        if (demo) L.missing = new java.util.TreeSet<>();
        if (demo && getIntent().hasExtra("lang") && !L.chosen(this).equals(getIntent().getStringExtra("lang"))) { WatchService.prefs(this).edit().putString("lang", getIntent().getStringExtra("lang")).commit(); L.load(this); tab = getIntent().getIntExtra("tab", 0); recreate(); return; }
        if (demo && getIntent().hasExtra("clip")) startActivity(new Intent(this, FaceActivity.class).putExtra("clip", getIntent().getStringExtra("clip")));
        if (demo) { Demo.fill(this); week = getIntent().getBooleanExtra("week", false); }
        if (demo && getIntent().hasExtra("bin")) try { WatchService.log("Test: " + Faces.add(this, "Own face", java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(getIntent().getStringExtra("bin"))))); } catch (java.io.IOException e) { WatchService.log("! " + e); }
        if (demo && getIntent().hasExtra("online")) { if (!getIntent().getStringExtra("online").isEmpty()) { OnlineFaces.folder = getIntent().getStringExtra("online"); OnlineFaces.branch = "screens"; } OnlineFaces.start = getIntent().getIntExtra("from", 0); startActivity(new Intent(this, OnlineFaces.class)); }
        if (b == null) Updater.whatsNew(this);
        if (demo && b == null && getIntent().hasExtra("selfupdate")) { Updater.forceQuestion = getIntent().hasExtra("ask"); Updater.test(this, getIntent().getStringExtra("selfupdate")); }
        if (demo) { WatchService.pretend = getIntent().hasExtra("pretend") ? getApplicationContext() : null; if (getIntent().hasExtra("backuptest")) Demo.backup(this); }
        if (demo && getIntent().hasExtra("camera")) { startActivity(new Intent(this, CameraActivity.class)); WatchService.ui.postDelayed(() -> WatchService.camera(this, 1), 9000); WatchService.ui.postDelayed(() -> WatchService.camera(this, 0), 16000); }
        if (demo && getIntent().hasExtra("update")) { Updater.pretendOld = true; WatchService.ui.postDelayed(() -> Updater.check(this, false), 300); }
        show(b == null ? getIntent().getIntExtra("tab", 0) % pages.length : b.getInt("tab"));
        if (b == null && !demo) {
            if (!allowed()) askPermissions();
            else if (WatchService.prefs(this).getString("mac", null) != null && WatchService.status.equals("Not connected")) WatchService.start(this, WatchService.CONNECT);
        }
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("tab", tab); }
    @Override protected void onResume() { super.onResume(); WatchService.listener = this::later; draw(); Updater.check(this, true); Stats.send(this); }
    @Override protected void onPause() { super.onPause(); stopScan(); WatchService.listener = null; }
    private void show(int n) {
        tab = n;
        if (n == ABOUT) drawApps();
        if (getActionBar() != null) { if (n > 4) { getActionBar().setTitle(L.t(SUB[n - 5])); getActionBar().show(); } else getActionBar().hide(); }
        for (int i = 0; i < pages.length; i++) pages[i].setVisibility(i == n ? View.VISIBLE : View.GONE);
        if (n == SETTINGS || n == STORAGE) measure();
        n = parent(n);
        for (int i = 0; i < 5; i++) {
            int col = i == n ? Ui.onAccent(this) : mute;
            tabs[i].setBackground(Ui.round(this, i == n ? accent : card, 20)); tabs[i].setSelected(i == n);
            ((ImageView) tabs[i].getChildAt(0)).setColorFilter(col); ((TextView) tabs[i].getChildAt(1)).setTextColor(col);
        }
    }

    @Override public void onBackPressed() { if (tab > 4) show(parent(tab)); else super.onBackPressed(); }
    @Override public boolean onOptionsItemSelected(MenuItem i) { if (i.getItemId() == android.R.id.home) { show(parent(tab)); return true; } return super.onOptionsItemSelected(i); }

    // ---- pages
    private void home() {
        countBox = section("Help count Watch9 users?");
        text(countBox, STATS, 15, ink);
        text(countBox, "You can change this later in About the app.", 13, mute).setPadding(0, dp(6), 0, 0);
        LinearLayout cr = row(countBox);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1); cp.setMargins(dp(3), 0, dp(3), 0); cr.addView(Ui.button(this, "Yes, count me", true, v -> { Stats.choose(this, true); draw(); }), cp);
        button(cr, "No thanks", v -> { Stats.choose(this, false); draw(); });
        LinearLayout c = section(null);
        status = text(c, "", 20, ink); status.setTypeface(Typeface.DEFAULT_BOLD);
        battery = text(c, "", 15, mute);
        LinearLayout r = row(c);
        connect = button(r, "Connect", v -> toggleLink());
        button(r, "Sync now", v -> { WatchService.syncTime(); WatchService.refresh(); Weather.update(this, false); });

        c = section("Steps today");
        ring = new RingView(this, accent, Ui.soft(this), ink, mute); c.addView(ring, new LinearLayout.LayoutParams(-1, dp(190)));
        r = row(c); distance = tile(r, "Distance"); kcal = tile(r, "Calories");
        todayChart = chart(c, true, accent);

        c = section("Latest readings");
        r = row(c); heart = tile(r, "Heart rate"); oxygen = tile(r, "Blood oxygen"); sleep = tile(r, "Last sleep");
        c = section("Weather");
        weather = text(c, "", 16, ink);
    }
    private void health() {
        LinearLayout r = row(page);
        Button a = button(r, "‹", v -> { shown = shown.minusDays(1); draw(); }); a.setContentDescription(L.t("Previous day")); a.setTextSize(24);
        day = new TextView(this); day.setGravity(Gravity.CENTER); day.setTextSize(17); day.setTextColor(ink); day.setTypeface(Typeface.DEFAULT_BOLD);
        r.addView(day, new LinearLayout.LayoutParams(0, -1, 3));
        a = button(r, "›", v -> { if (shown.isBefore(LocalDate.now())) { shown = shown.plusDays(1); draw(); } }); a.setContentDescription(L.t("Next day")); a.setTextSize(24);
        r = row(page);
        dayMode = button(r, "One day", v -> { week = false; draw(); }); weekMode = button(r, "7 days", v -> { week = true; draw(); });
        LinearLayout c = section("Steps");
        stepSum = text(c, "", 15, mute); stepChart = chart(c, true, accent); stepWeek = weekly(c, accent, 0);
        c = section("Heart rate");
        heartSum = text(c, "", 15, mute); heartChart = chart(c, false, 0xFFD9534F); heartWeek = weekly(c, 0xFFD9534F, 40);
        c = section("Blood oxygen");
        oxSum = text(c, "", 15, mute); oxChart = chart(c, false, 0xFF3F8FD2); oxWeek = weekly(c, 0xFF3F8FD2, 88);
        c = section("Sleep");
        sleepSum = text(c, "", 15, mute);
        sleepChart = new SleepView(this, mute); c.addView(sleepChart, new LinearLayout.LayoutParams(-1, dp(130))); sleepWeek = weekly(c, 0xFF7A6BD0, 0);
        text(page, "Readings from this watch are estimates, not medical measurements.", 13, mute).setPadding(dp(4), dp(12), dp(4), 0);
    }
    private void watch() {
        LinearLayout c = section("Find and camera"), r = row(c);
        button(r, "Watch camera", v -> startActivity(new Intent(this, CameraActivity.class)));
        button(r, "Find watch", v -> WatchService.command(Proto.write(Proto.FIND, 0), "find watch"));

        c = section("Alarms");
        alarmBox = new LinearLayout(this); alarmBox.setOrientation(LinearLayout.VERTICAL); c.addView(alarmBox);
        button(row(c), "Add alarm", v -> addAlarm());

        remindersOn = opener("Reminders", v -> sub(REMINDERS));
        settingsOn = opener("Watch settings", v -> sub(WATCH_SETTINGS));
        aboutOn = opener("About the watch", v -> about());
    }
    /** A card that opens a page or a window. Returns the line under the title. */
    private TextView opener(String name, View.OnClickListener a) {
        LinearLayout go = section(null); go.setBackground(Ui.round(this, card, 18)); go.setOnClickListener(a);
        TextView title = text(go, name, 17, ink); title.setTypeface(Typeface.DEFAULT_BOLD);
        android.graphics.drawable.Drawable next = getDrawable(R.drawable.ic_next).mutate(); next.setTint(mute); title.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, next, null);
        return text(go, "", 15, mute);
    }
    private void sub(int n) { pages[n].scrollTo(0, 0); show(n); }
    private void about() {
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(L.t("About the watch")).setPositiveButton(L.t("Close"), null);
        if (WatchService.features.isEmpty()) { b.setMessage(L.t("Connect the watch to see its details.")).show(); return; }
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(24), dp(8), dp(24), dp(8));
        details(l, WatchService.info);
        TextView t = text(l, "What it supports", 15, ink); t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, dp(14), 0, dp(4));
        details(l, WatchService.features);
        ScrollView s = new ScrollView(this); s.addView(l);
        b.setView(s).setNeutralButton(L.t("Copy hardware code"), (d, i) -> {
            String h = WatchService.info.get("Hardware code");
            if (h == null) { toast(WatchService.ready ? "The watch has not sent it yet. Try again in a moment." : "Connect the watch first"); if (WatchService.ready) WatchService.command(Proto.read(Proto.PRODUCT), "read hardware code"); return; }
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Hardware code", h)); toast("Copied: " + h);
        }).show();
    }
    private void details(LinearLayout to, Map<String, String> m) {
        for (Map.Entry<String, String> e : m.entrySet()) {
            LinearLayout r = row(to);
            TextView k = text(r, e.getKey(), 15, mute), v = text(r, e.getValue(), 15, ink);
            k.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1)); v.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1)); v.setGravity(Gravity.END);
        }
    }
    private void watchSettings() {
        LinearLayout c = section("Screen");
        wristOn = sw(c, "Raise wrist to wake the screen", on -> {
            int[] w = WatchService.wrist == null ? new int[]{0, 0, 0, 0, 23, 59} : WatchService.wrist;
            if (w[2] == w[4] && w[3] == w[5]) { w[2] = 0; w[3] = 0; w[4] = 23; w[5] = 59; }
            w[0] = on ? 1 : 0; WatchService.wrist = w;
            sendWrist(w);
        });
        wristText = link(c, v -> editWrist());

        c = section("Activity");
        goalSet = link(c, v -> editGoal());
        button(row(c), "Heart rate all day: on or off", v -> new AlertDialog.Builder(this).setTitle(L.t("Measure heart rate all day"))
                .setMessage(L.t("Gives you a full chart, but uses more of the watch battery."))
                .setPositiveButton(L.t("Turn on"), (d, i) -> WatchService.command(Proto.write(Proto.ALL_DAY, 1, 1), "all-day heart rate on"))
                .setNegativeButton(L.t("Turn off"), (d, i) -> WatchService.command(Proto.write(Proto.ALL_DAY, 1, 0), "all-day heart rate off")).show());

        c = section("Clock and units");
        choice(c, "Clock", "clock", new String[]{"24-hour", "12-hour"}, Proto.CLOCK);
        choice(c, "Distance", "units", new String[]{"Kilometres", "Miles"}, Proto.UNITS);
        choice(c, "Temperature", "temp", new String[]{"Celsius", "Fahrenheit"}, Proto.TEMP_UNIT);
    }
    private void reminders() {
        LinearLayout c = section("Sedentary reminder");
        sitOn = remind(c, "Remind me to move", true); sitText = link(c, v -> editReminder(true));

        c = section("Drinking water reminder");
        drinkOn = remind(c, "Remind me to drink", false); drinkText = link(c, v -> editReminder(false));

        c = section("Medication reminder");
        medOn = sw(c, "Remind me to take medicine", on -> {
            int[] m = medicine();
            if (on && !anyTime(m)) { draw(); editMedicine(); return; }
            m[0] = on ? 1 : 0; sendMedicine(m);
        });
        medText = link(c, v -> editMedicine());
        text(c, "For important medicine, set an alarm on the phone as well.", 13, mute);

        c = section("Female health");
        cycleOn = sw(c, "Menstrual period", on -> { if (on && !WatchService.prefs(this).contains("cycleDay")) { draw(); editCycle(); return; } int[] w = cycle(); w[0] = on ? 1 : 0; sendCycle(w, WatchService.prefs(this).getLong("cycleDay", LocalDate.now().toEpochDay())); });
        cycleText = link(c, v -> editCycle());
        text(c, "The dates stay on this phone and the watch. They are an estimate, not medical advice.", 13, mute);
    }
    private void faces() {
        LinearLayout c = section("Add a face");
        text(c, "Use a photo, a GIF or a short video, or open .bin faces (Wearfit, or ones made for this watch). The watch draws its own clock on top.", 15, mute);
        LinearLayout r = row(c);
        button(r, "Add .bin file", v -> {
            try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 5); }
            catch (ActivityNotFoundException e) { toast("No file picker on this phone"); }
        });
        button(r, "Photo or video", v -> startActivity(new Intent(this, FaceActivity.class)));
        button(row(c), "Download faces from GitHub", v -> startActivity(new Intent(this, OnlineFaces.class)));
        button(row(c), "Add ready-made moving faces", v -> {
            toast("Adding…");
            new Thread(() -> {
                int n = -1;
                try { n = Faces.addReadyMade(this); } catch (Exception e) { WatchService.log("! Ready-made faces: " + e); }
                int added = n;
                runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return; draw(); toast(added < 0 ? "Could not add them, see the log" : added == 0 ? "You already have them all" : "Added " + added + " moving faces"); });
            }).start();
        });
        button(row(c), "Sent faces: send one again", v -> startActivity(new Intent(this, SentFaces.class)));
        faceBox = new LinearLayout(this); faceBox.setOrientation(LinearLayout.VERTICAL);
        page.addView(faceBox, new LinearLayout.LayoutParams(-1, -2));
    }
    private LinearLayout faceBox;
    private String facesDrawn;
    private void drawFaces() {
        List<java.io.File> l = Faces.all(this);
        if (l.toString().equals(facesDrawn)) return;
        facesDrawn = l.toString();
        faceBox.removeAllViews();
        if (l.isEmpty()) { text(faceBox, "Your faces will appear here.", 15, mute).setPadding(dp(16), dp(20), 0, 0); return; }
        for (int i = 0; i < l.size(); i += 2) {
            LinearLayout r = row(faceBox);
            for (int k = i; k < i + 2; k++) {
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.topMargin = dp(6); p.setMarginStart(k == i ? 0 : dp(6)); p.setMarginEnd(k == i ? dp(6) : 0);
                if (k >= l.size()) { r.addView(new View(this), p); continue; }
                java.io.File f = l.get(k), t = Faces.thumb(f);
                LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); b.setPadding(dp(12), dp(12), dp(12), dp(10)); b.setBackground(Ui.round(this, card, 18));
                ImageView im = new ImageView(this); im.setImageBitmap(android.graphics.BitmapFactory.decodeFile((t.exists() ? t : f).getPath())); im.setScaleType(ImageView.ScaleType.CENTER_CROP); im.setContentDescription(Faces.name(f));
                GradientDrawable g = new GradientDrawable(); g.setColor(Color.BLACK); g.setCornerRadius(dp(26)); im.setBackground(g); im.setClipToOutline(true);
                b.addView(im, new LinearLayout.LayoutParams(-1, dp(180)));
                TextView n = text(b, "", 14, ink); n.setText(Faces.name(f)); n.setSingleLine(true); n.setEllipsize(android.text.TextUtils.TruncateAt.END); n.setPadding(0, dp(6), 0, dp(4));
                View.OnClickListener open = v -> startActivity(new Intent(this, FaceActivity.class).putExtra("face", f.getPath()));
                b.setOnClickListener(open);
                LinearLayout x = row(b);
                Ui.narrow(button(x, "Use", open));
                Ui.narrow(button(x, "Delete", v -> new AlertDialog.Builder(this).setMessage(L.t("Delete $ from the app?", Faces.name(f))).setPositiveButton(L.t("Delete"), (d, w) -> { Faces.delete(f); draw(); }).setNegativeButton(L.t("Cancel"), null).show()));
                r.addView(b, p);
            }
        }
    }
    @Override protected void onActivityResult(int q, int res, Intent i) {
        if (res != RESULT_OK || i == null) return;
        if (q == 6 && i.getData() != null) copy(i.getData(), true, false);
        if (q == 7 && i.getData() != null) new AlertDialog.Builder(this).setTitle(L.t("Restore")).setMessage(L.t("Faces are added to the ones you have. Restoring the settings replaces the ones on this phone."))
                .setPositiveButton(L.t("Settings and faces"), (d, w) -> copy(i.getData(), false, true)).setNeutralButton(L.t("Faces only"), (d, w) -> copy(i.getData(), false, false)).setNegativeButton(L.t("Cancel"), null).show();
        if (q != 5) return;
        List<Uri> l = new ArrayList<>();
        if (i.getClipData() != null) for (int k = 0; k < i.getClipData().getItemCount(); k++) l.add(i.getClipData().getItemAt(k).getUri()); else if (i.getData() != null) l.add(i.getData());
        toast(l.size() == 1 ? "Opening the face…" : "Opening " + l.size() + " faces…");
        new Thread(() -> {
            StringBuilder bad = new StringBuilder();
            for (Uri u : l) { String e = Faces.add(this, u); if (e != null) bad.append(bad.length() == 0 ? "" : "\n\n").append(e); }
            runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return; draw(); if (bad.length() > 0) new AlertDialog.Builder(this).setTitle(L.t("Not added")).setMessage(L.t(bad)).setPositiveButton(L.t("OK"), null).show(); });
        }).start();
    }
    private void settings() {
        fixBox = section("Needs your attention");
        setupOn = opener("Permissions and setup", v -> sub(SETUP));
        noticesOn = opener("Notifications", v -> sub(NOTICES));
        callsOn = opener("Calls", v -> sub(CALLS));
        weatherOn = opener("Weather", v -> sub(WEATHER));
        linkOn = opener("Connection", v -> sub(CONNECTION));
        opener("Theme", v -> sub(THEME)).setText(L.t(Ui.THEMES[Ui.theme(this)]) + L.comma() + L.t(Ui.TONES[Ui.tone(this)]).toLowerCase(L.locale()));
        TextView lang = opener("Language", v -> sub(LANGUAGE)); int at = Math.max(0, Arrays.asList(L.CODES).indexOf(L.chosen(this)));
        lang.setText(L.t(L.NAMES[at]) + (L.t("Language").equals("Language") ? "" : "  ·  Language"));      // so that it can be found again after a wrong tap
        opener("Backup", v -> sub(BACKUP)).setText(L.t("Settings and faces in one file"));
        storageOn = opener("Storage", v -> sub(STORAGE));
        opener("Help", v -> sub(HELP)).setText(L.t("Answers to common problems"));
        appOn = opener("About the app", v -> sub(ABOUT));
    }
    private void notices() {
        LinearLayout c = section("Messages on the watch");
        access = text(c, "", 14, mute);
        pref(c, "Send notifications to the watch", "forward", true);
        LinearLayout r = row(c);
        button(r, "Notification access", v -> noticeAccess());
        button(r, "Choose apps", v -> apps());
        button(row(c), "Send a test message", v -> WatchService.push(Proto.T_WHATSAPP, "Watch9", "Hello from our own app", "test"));
    }
    private void calls() {
        LinearLayout c = section("Phone calls");
        pref(c, "Show incoming calls on the watch", "calls", true);
        rejectSwitch = sw(c, "Reject calls from the watch", on -> {
            WatchService.prefs(this).edit().putBoolean("reject", on).apply(); later();
            if (on && checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.ANSWER_PHONE_CALLS}, 2);
        });
        button(row(c), "Send a test call", v -> WatchService.push(Proto.T_CALL, "Watch9", "Incoming call", "test call"));
        text(c, "Calls need notification access, and \"Send notifications to the watch\" must be on.", 13, mute).setPadding(0, dp(8), 0, 0);
    }
    private void weatherPage() {
        LinearLayout c = section("Your town"), r;
        town = text(c, "", 16, ink);
        r = row(c);
        button(r, "Choose town", v -> chooseTown());
        button(r, "Update now", v -> { if (WatchService.prefs(this).getString("place", null) == null) chooseTown(); else Weather.update(this, true); });
        text(c, "The forecast comes from open-meteo.com and goes to the watch as well.", 13, mute).setPadding(0, dp(8), 0, 0);
    }
    private void connection() {
        LinearLayout c = section("The watch");
        linkText = text(c, "", 16, ink);
        button(row(c), "Choose another watch", v -> scan());
        c = section("In the background");
        text(c, "If the connection drops when the screen is off, let Android keep Watch9 running.", 15, mute);
        button(row(c), "Allow running in background", v -> background());
    }
    private void theme() {
        LinearLayout c = section("Theme"), r = row(c);
        for (int i = 0; i < 3; i++) { int n = i; if (i == 1) r = row(c); mode(button(r, Ui.THEMES[i], v -> look("theme", n)), Ui.theme(this) == i); }
        c = section("Colour");
        for (int i = 0; i < Ui.TONES.length; i++) {
            if (i % 3 == 0) r = row(c);
            int n = i; boolean on = Ui.tone(this) == i;
            LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER); l.setPadding(0, dp(10), 0, dp(10));
            l.setBackground(Ui.round(this, on ? Ui.soft(this) : card, 14)); l.setSelected(on); l.setContentDescription(L.t(Ui.TONES[i] + (on ? ", chosen" : ""))); l.setOnClickListener(v -> look("tone", n));
            View dot = new View(this); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(Ui.accent(this, i)); dot.setBackground(g);
            l.addView(dot, new LinearLayout.LayoutParams(dp(36), dp(36)));
            TextView t = new TextView(this); t.setText(L.t(Ui.TONES[i])); t.setTextSize(14); t.setTextColor(on ? accent : ink); if (on) t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, dp(6), 0, 0); l.addView(t, new LinearLayout.LayoutParams(-2, -2));
            r.addView(l, new LinearLayout.LayoutParams(0, -2, 1));
        }
    }
    private void language() {
        LinearLayout c = section("Language"), r = row(c);
        for (int i = 0; i < L.CODES.length; i++) { String l = L.CODES[i]; if (i % 2 == 1) r = row(c); mode(button(r, L.NAMES[i], v -> speak(l)), L.chosen(this).equals(l)); }
        text(c, "Something translated wrong? Please report it on GitHub.", 13, mute).setPadding(0, dp(10), 0, 0);
        button(row(c), "Report a mistake", v -> web("/issues"));
    }
    private void speak(String l) {
        if (L.chosen(this).equals(l)) return;
        WatchService.prefs(this).edit().putString("lang", l).apply();
        L.load(this); WatchService.renamed(); recreate();
    }
    private void look(String key, int n) {
        if (WatchService.prefs(this).getInt(key, 0) == n) return;
        WatchService.prefs(this).edit().putInt(key, n).apply(); recreate();
    }
    private void storage() {
        LinearLayout c = section("Used by Watch9");
        for (int i = 0; i < storageText.length; i++) {
            LinearLayout r = row(c); TextView n = text(r, STORED[i], 15, ink); n.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1)); n.setPaddingRelative(0, 0, dp(12), 0);
            storageText[i] = text(r, "…", 15, ink); storageText[i].setLayoutParams(new LinearLayout.LayoutParams(-2, -2)); if (i == 6) { n.setTypeface(Typeface.DEFAULT_BOLD); storageText[i].setTypeface(Typeface.DEFAULT_BOLD); }
            if (i < MEANING.length) text(c, MEANING[i], 13, mute).setPadding(0, 0, 0, dp(8));
        }
        text(c, "Faces are kept in the app's own folder on this phone, where other apps cannot see them. Uninstalling Watch9 removes them, so make a backup first.", 13, mute).setPadding(0, dp(10), 0, 0);
        c = section("Free up space");
        button(row(c), "Delete downloaded faces", v -> clean("Delete downloaded faces", stored == null ? 0 : stored.downloads, stored == null ? 0 : stored.downloadBytes, "You can download them again from GitHub.", () -> Storage.deleteDownloads(this)));
        button(row(c), "Delete all faces in the app", v -> clean("Delete all faces in the app", stored == null ? 0 : stored.downloads + stored.others, stored == null ? 0 : stored.downloadBytes + stored.otherBytes, "This includes the ones you added yourself. Without a backup or the original files they are gone.", () -> Storage.deleteFaces(this)));
        button(row(c), "Delete sent faces", v -> clean("Delete sent faces", stored == null ? 0 : stored.sent, stored == null ? 0 : stored.sentBytes, "The watch cannot give them back. Without a backup they are gone.", () -> Storage.deleteSent(this)));
        button(row(c), "Clear temporary files", v -> { if (stored != null && stored.temporaryBytes > 0) work(() -> Storage.deleteTemporary(this)); else toast("Nothing to delete"); });
        text(c, "This only cleans the phone. Faces on the watch stay there.", 13, mute).setPadding(0, dp(10), 0, 0);
    }
    /** Asks first, with the number and the size. */
    private void clean(String title, int count, long bytes, String warning, Runnable delete) {
        if (count == 0) { toast("Nothing to delete"); return; }
        new AlertDialog.Builder(this).setTitle(L.t(title)).setMessage(L.first(L.t(count + (count == 1 ? " face" : " faces"))) + L.comma() + L.t(Storage.text(bytes)) + ".\n\n" + L.t(warning) + " " + L.t("Faces on the watch stay there."))
                .setPositiveButton(L.t("Delete"), (d, w) -> { WatchService.log(title + ": " + count); work(delete); }).setNegativeButton(L.t("Cancel"), null).show();
    }
    private void work(Runnable r) { new Thread(() -> { r.run(); runOnUiThread(() -> { if (isFinishing() || isDestroyed()) return; toast("Deleted"); draw(); measure(); }); }).start(); }
    /** Adds up the files in the background and shows the result. */
    private void measure() {
        new Thread(() -> {
            Storage s = Storage.read(this);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                stored = s; storageOn.setText(L.t(Storage.text(s.all())));
                String[] t = {part(s.downloads, s.downloadBytes), part(s.others, s.otherBytes), part(s.sent, s.sentBytes), Storage.text(s.temporaryBytes), Storage.text(s.logBytes), Storage.text(s.restBytes), Storage.text(s.all()), Storage.text(s.free)};
                for (int i = 0; i < t.length; i++) storageText[i].setText(L.t(t[i]));
            });
        }).start();
    }
    private static String part(int count, long bytes) { return count == 0 ? "–" : count + "  ·  " + Storage.text(bytes); }
    private void backup() {
        LinearLayout c = section("Move to another phone");
        text(c, "Saves your settings, the faces in the app and the sent faces in one file. Alarms and reminders are kept by the watch itself. Health readings and the log are not in the file.", 15, mute);
        sw(c, "Include menstrual period dates", on -> withCycle = on);
        text(c, "The file is not locked, so anyone who gets it can read what is in it.", 13, mute);
        LinearLayout r = row(c);
        button(r, "Back up", v -> file(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip").putExtra(Intent.EXTRA_TITLE, "Watch9_backup_" + LocalDate.now() + ".zip"), 6));
        button(r, "Restore", v -> file(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), 7));
    }
    private void file(Intent i, int q) { try { startActivityForResult(i.addCategory(Intent.CATEGORY_OPENABLE), q); } catch (ActivityNotFoundException e) { toast("No file picker on this phone"); } }
    private void copy(Uri u, boolean save, boolean settings) {
        toast("One moment…"); boolean cycle = withCycle;
        new Thread(() -> {
            String s; boolean good = false;
            try {
                if (save) try (java.io.OutputStream o = getContentResolver().openOutputStream(u)) { s = Backup.write(this, o, cycle); }
                else s = Backup.read(this, () -> getContentResolver().openInputStream(u), settings);
                good = true;
            } catch (Exception e) { WatchService.log("! Backup: " + e); s = save ? "Could not save the file" : "This file could not be read"; }
            String say = s; boolean again = good && settings;
            runOnUiThread(() -> { toast(say); if (isFinishing() || isDestroyed()) return; if (again) recreate(); else draw(); });
        }).start();
    }
    private void aboutApp() {
        LinearLayout c = section("Watch9"), r;
        appText = text(c, "", 16, ink);
        button(row(c), "Check for updates", v -> Updater.check(this, false));
        pref(c, "Check for updates automatically", "autoupdate", true);
        countSwitch = sw(c, "Count me in usage stats", on -> { Stats.choose(this, on); later(); });
        text(c, STATS, 13, mute);
        c = section("More");
        r = row(c);
        button(r, "What's new", v -> web("/blob/main/CHANGELOG.md"));
        button(r, "GitHub page", v -> web(""));
        r = row(c);
        button(r, "Open log", v -> startActivity(new Intent(this, LogActivity.class)));
        if (ReportDialog.available()) { button(r, "Send a report", v -> ReportDialog.show(this)); text(c, "Something does not work? Send a report to the developer. You can read it before it goes.", 13, mute).setPadding(0, dp(8), 0, 0); }
        text(c, "Made by AfroUSApl. Not connected with the maker of the watch.", 13, mute).setPadding(0, dp(8), 0, 0);
        appsBox = section("More apps");
        text(appsBox, "Other free apps by the same developer. Tap a name to see it on GitHub.", 13, mute);
    }
    private LinearLayout appsBox;
    private String appsDrawn = "";
    private void drawApps() {
        if (WatchService.prefs(this).getBoolean("autoupdate", true)) OtherApps.check();
        StringBuilder key = new StringBuilder(); List<Runnable> rows = new ArrayList<>();
        for (OtherApps.One a : OtherApps.ALL) {
            OtherApps.tidy(this, a);
            android.content.pm.PackageInfo p = OtherApps.installed(this, a); boolean newer = OtherApps.newer(a, p), wait = a.busy && !a.asked;
            String state = !a.note.isEmpty() ? a.note : p == null ? "Not installed" : "Installed: v" + p.versionName + (newer ? "  ·  New version: v" + a.latest.optString("versionName") : "");
            String action = p == null ? "Install" : newer ? "Update" : "Open";
            key.append(state).append(action).append(wait).append('|');
            rows.add(() -> {
                View d = new View(this); d.setBackgroundColor(line); LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, dp(1)); dl.topMargin = dp(4); appsBox.addView(d, dl);
                LinearLayout r = row(appsBox), t = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(0, dp(10), 0, dp(6));
                TextView e = new TextView(this); e.setText(a.icon); e.setTextSize(24); e.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); e.setPaddingRelative(0, 0, dp(12), 0); r.addView(e);
                t.setOrientation(LinearLayout.VERTICAL); t.setPaddingRelative(0, 0, dp(12), 0); r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
                TextView n = text(t, "", 16, ink); n.setText(a.name); n.setTypeface(Typeface.DEFAULT_BOLD);
                text(t, a.about, 13, mute); text(t, state, 13, newer || wait ? accent : mute).setPadding(0, dp(3), 0, 0);
                t.setOnClickListener(v -> OtherApps.page(this, a));
                Button b = Ui.button(this, action, newer, v -> { if (action.equals("Open")) OtherApps.open(this, a); else OtherApps.install(this, a); });
                b.setPadding(dp(14), dp(6), dp(14), dp(6)); b.setContentDescription(L.t(action) + ": " + a.name); b.setEnabled(!wait); b.setAlpha(wait ? .5f : 1); r.addView(b, new LinearLayout.LayoutParams(-2, -2));
            });
        }
        if (appsDrawn.contentEquals(key)) return;
        appsDrawn = key.toString();
        appsBox.removeViews(2, appsBox.getChildCount() - 2); for (Runnable x : rows) x.run();
    }
    private void web(String page) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/AfroUSApl/Watch9" + page))); } catch (ActivityNotFoundException e) { toast("No browser on this phone"); } }
    private void noticeAccess() { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
    /** What stops the app from doing its job, each with a button to put it right. The card is hidden when all is well. */
    private void drawFixes(boolean noticeAccess) {
        SharedPreferences p = WatchService.prefs(this);
        BluetoothAdapter ad = getSystemService(BluetoothManager.class).getAdapter();
        boolean perm = !allowed(), blue = !perm && ad != null && !ad.isEnabled(), access = !noticeAccess && p.getBoolean("forward", true),
                sleep = !p.getBoolean("sleepOk", false) && !getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        String key = perm + " " + blue + " " + access + " " + sleep;
        if (key.equals(fixDrawn)) return;
        fixDrawn = key;
        fixBox.removeViews(1, fixBox.getChildCount() - 1); fixBox.setVisibility(perm || blue || access || sleep ? View.VISIBLE : View.GONE);
        if (perm) fix("Watch9 is not allowed to find the watch.", v -> askPermissions(), null);
        if (blue) fix("Bluetooth is off.", v -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)), null);
        if (access) fix("Messages and calls can't reach the watch: notification access is off.", v -> noticeAccess(), null);
        if (sleep) fix("Android may stop Watch9 when the screen is off.", v -> background(), v -> { p.edit().putBoolean("sleepOk", true).apply(); draw(); });
    }
    private void fix(String what, View.OnClickListener a, View.OnClickListener hide) {
        text(fixBox, what, 15, ink).setPadding(0, dp(8), 0, 0);
        LinearLayout r = row(fixBox); button(r, "Fix", a); if (hide != null) button(r, "Hide", hide);
    }
    private Switch rejectSwitch;

    // ---- showing data
    private void later() { if (!drawPending) { drawPending = true; WatchService.ui.postDelayed(() -> { drawPending = false; draw(); }, 200); } }
    private void draw() {
        SharedPreferences p = WatchService.prefs(this);
        filling = true;
        status.setText(L.t(WatchService.status)); status.setTextColor(WatchService.ready ? accent : ink);
        String bat = WatchService.info.get("Battery");
        battery.setText(L.t(bat == null ? "" : "Watch battery " + bat));
        connect.setText(L.t(active() ? "Disconnect" : "Connect"));
        int goal = p.getInt("goal", 8000);
        boolean miles = p.getInt("units", 0) == 1;
        ring.set(WatchService.steps / (float) goal, String.format(L.numbers(), "%,d", WatchService.steps), L.t(String.format(L.numbers(), "%d%% of %,d", WatchService.steps * 100 / goal, goal)));
        int[] now = Health.get(this, Health.STEPS, LocalDate.now());
        todayChart.set(now, L.t("Steps by hour")); todayChart.setVisibility(now.length == 0 ? View.GONE : View.VISIBLE);
        distance.setText(L.t(String.format(L.numbers(), miles ? "%.2f mi" : "%.2f km", WatchService.metres / (miles ? 1609.34 : 1000))));
        kcal.setText(L.t(WatchService.kcal + " kcal"));
        heart.setText(L.t(WatchService.heart == 0 ? "–" : WatchService.heart + " bpm"));
        oxygen.setText(L.t(WatchService.oxygen == 0 ? "–" : WatchService.oxygen + "%"));
        int[] last = Health.get(this, Health.SLEEP, LocalDate.now());
        sleep.setText(L.t(last.length < 4 ? "–" : hm(asleep(last))));
        String w = Weather.text(this), name = p.getString("town", null);
        weather.setText(L.t(name == null ? L.t("Choose a town in Settings to see the weather here and on the watch.") : name + "\n" + L.t(w.isEmpty() ? "No recent forecast" : w)));
        town.setText(L.t(name == null ? L.t("No town chosen") : name));

        day.setText(L.t(shown.equals(LocalDate.now()) ? L.t("Today") : shown.equals(LocalDate.now().minusDays(1)) ? L.t("Yesterday") : shown.format(L.date("EEEdMMM"))));
        mode(dayMode, !week); mode(weekMode, week);
        for (View x : new View[]{stepChart, heartChart, oxChart, sleepChart}) x.setVisibility(week ? View.GONE : View.VISIBLE);
        for (View x : new View[]{stepWeek, heartWeek, oxWeek, sleepWeek}) x.setVisibility(week ? View.VISIBLE : View.GONE);
        if (week) drawWeek(); else drawDay();

        drawAlarms(); drawFaces();
        reminder(sitOn, sitText, WatchService.sit); reminder(drinkOn, drinkText, WatchService.drink);
        wristOn.setChecked(WatchService.wrist != null && WatchService.wrist[0] == 1);
        int[] wr = WatchService.wrist, m = medicine(), cy = cycle();
        wristText.setText(L.t((wr == null || allDay(wr) ? "All day" : String.format(L.numbers(), "From %02d:%02d to %02d:%02d", wr[2], wr[3], wr[4], wr[5])) + ". Tap to change"));
        medOn.setChecked(m[0] == 1);
        StringBuilder mt = new StringBuilder();
        for (int i = 2; i < 8; i += 2) if (m[i] + m[i + 1] > 0 && (i == 2 || m[i] != m[2] || m[i + 1] != m[3])) mt.append(mt.length() == 0 ? "" : ", ").append(String.format(L.numbers(), "%02d:%02d", m[i], m[i + 1]));
        medText.setText(L.t(mt.length() == 0 ? "Up to 3 times a day. Tap to set" : mt + ", " + days(new int[]{0, 3, m[1]}) + ". Tap to change"));
        cycleOn.setChecked(cy[0] == 1);
        if (!p.contains("cycleDay")) cycleText.setText(L.t("Reminds before the next period. Tap to set"));
        else cycleText.setText(L.t("Next about $", LocalDate.ofEpochDay(Proto.nextPeriod(p.getLong("cycleDay", 0), cy[3], LocalDate.now().toEpochDay())).format(L.date("dMMMM"))) + L.comma() + L.t("reminder " + cy[1] + (cy[1] == 1 ? " day" : " days") + " before. Tap to change"));
        List<String> on4 = new ArrayList<>();
        if (sitOn.isChecked()) on4.add("sedentary"); if (drinkOn.isChecked()) on4.add("water"); if (medOn.isChecked()) on4.add("medication"); if (cycleOn.isChecked()) on4.add("period");
        remindersOn.setText(L.t(on4.isEmpty() ? "Sitting, water, medication and period. All off" : "On: " + String.join(", ", on4)));
        goalSet.setText(L.t(String.format(L.numbers(), "Step goal: %,d", goal)));
        int[] u = {p.getInt("clock", -1), p.getInt("units", -1)};
        settingsOn.setText(L.t("Raise to wake " + (wristOn.isChecked() ? "on" : "off") + String.format(L.numbers(), ", goal %,d", goal) + (u[0] < 0 ? "" : u[0] == 0 ? ", 24-hour" : ", 12-hour") + (u[1] < 0 ? "" : u[1] == 0 ? ", km" : ", miles")));
        String fw = WatchService.info.get("Firmware");
        aboutOn.setText(L.t(WatchService.features.isEmpty() ? "Connect the watch to see its details" : fw == null ? "Details and what it supports" : L.t("Firmware $", fw)));
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean can = on != null && on.contains(getPackageName()), send = p.getBoolean("forward", true), show = p.getBoolean("calls", true);
        access.setText(L.t(can ? "Notification access is on" : "Notification access is off. Turn it on with the button below."));
        Set<String> seen = new HashSet<>(p.getStringSet("seen", Collections.emptySet())); seen.removeAll(p.getStringSet("blocked", Collections.emptySet()));
        noticesOn.setText(L.t(!send ? "Off" : !can ? "Access is off" : seen.isEmpty() ? "On" : "On, " + seen.size() + (seen.size() == 1 ? " app" : " apps")));
        callsOn.setText(L.t(!show || !send ? "Not shown on the watch" : !can ? "Access is off" : "Shown on the watch" + (p.getBoolean("reject", false) ? ", can be rejected" : "")));
        weatherOn.setText(L.t(name == null ? L.t("No town chosen") : name.split(",")[0] + (w.isEmpty() ? "" : ", " + L.t(w.split("\n")[0]))));
        linkOn.setText(L.t(WatchService.status)); linkText.setText(L.t(WatchService.status));
        appOn.setText(L.t(Updater.state(this))); appText.setText(L.t(Updater.state(this)));
        drawFixes(can); drawSetup(can); if (tab == ABOUT) drawApps();
        countBox.setVisibility(Stats.asked(this) ? View.GONE : View.VISIBLE); countSwitch.setChecked(Stats.on(this));
        rejectSwitch.setChecked(p.getBoolean("reject", false) && checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED);
        filling = false;
    }
    private void mode(Button b, boolean on) { b.setBackground(Ui.round(this, on ? accent : Ui.soft(this), 14)); b.setTextColor(on ? Ui.onAccent(this) : accent); b.setSelected(on); }
    private void drawWeek() {
        double[][] v = new double[4][7];
        String[][] t = new String[4][7];
        String[] names = new String[7];
        for (int i = 0; i < 7; i++) {
            LocalDate d = shown.minusDays(6 - i);
            names[i] = L.t(DAYS[d.getDayOfWeek().getValue() % 7]);
            for (int x : Health.get(this, Health.STEPS, d)) v[0][i] += x;
            v[1][i] = mean(Health.get(this, Health.HR, d)); v[2][i] = mean(Health.get(this, Health.OX, d)); v[3][i] = asleep(Health.get(this, Health.SLEEP, d)) / 60.0;
            t[0][i] = v[0][i] >= 1000 ? String.format(L.numbers(), "%.1fk", v[0][i] / 1000) : String.valueOf((int) v[0][i]);
            t[1][i] = String.valueOf(Math.round(v[1][i])); t[2][i] = Math.round(v[2][i]) + "%"; t[3][i] = String.format(L.numbers(), "%.1fh", v[3][i]);
        }
        stepWeek.set(v[0], L.all(t[0]), names); heartWeek.set(v[1], t[1], names); oxWeek.set(v[2], t[2], names); sleepWeek.set(v[3], L.all(t[3]), names);
        double[] m = new double[4];
        for (int k = 0; k < 4; k++) { int n = 0; for (double x : v[k]) if (x > 0) { m[k] += x; n++; } if (n > 0) m[k] /= n; }
        stepSum.setText(L.t(m[0] == 0 ? "" : String.format(L.numbers(), "Average %,d a day", Math.round(m[0])))); heartSum.setText(L.t(m[1] == 0 ? "" : "Average " + Math.round(m[1]) + " bpm"));
        oxSum.setText(L.t(m[2] == 0 ? "" : "Average " + Math.round(m[2]) + "%")); sleepSum.setText(L.t(m[3] == 0 ? "" : "Average " + hm((int) Math.round(m[3] * 60)) + " a night"));
    }
    private static double mean(int[] v) { int s = 0, n = 0; for (int x : v) if (x > 0) { s += x; n++; } return n == 0 ? 0 : s / (double) n; }
    private void drawDay() {
        int[] v = Health.get(this, Health.STEPS, shown);
        int sum = 0; for (int x : v) sum += x;
        stepSum.setText(L.t(String.format(L.numbers(), "%,d steps", sum))); stepChart.set(v, stepSum.getText().toString());
        heartSum.setText(L.t(range(v = Health.get(this, Health.HR, shown), " bpm"))); heartChart.set(v, heartSum.getText().toString());
        oxSum.setText(L.t(range(v = Health.get(this, Health.OX, shown), "%"))); oxChart.set(v, oxSum.getText().toString());
        v = Health.get(this, Health.SLEEP, shown);
        int[] m = new int[3]; for (int i = 2; i + 1 < v.length; i += 2) m[SleepView.row(v[i])] += v[i + 1];
        sleepSum.setText(L.t(v.length < 4 ? "" : hm(m[1] + m[2]) + " asleep: " + hm(m[2]) + " deep, " + hm(m[1]) + " light" + (m[0] > 0 ? ", " + hm(m[0]) + " awake" : "")));
        sleepChart.set(v); sleepChart.setContentDescription(sleepSum.getText());
    }
    private static int asleep(int[] v) { int s = 0; for (int i = 2; i + 1 < v.length; i += 2) if (v[i] != 0) s += v[i + 1]; return s; }
    private static String hm(int min) { return min < 60 ? min + " min" : min / 60 + " h " + min % 60 + " min"; }
    private static String range(int[] v, String unit) {
        int lo = 999, hi = 0, sum = 0, n = 0;
        for (int x : v) if (x > 0) { lo = Math.min(lo, x); hi = Math.max(hi, x); sum += x; n++; }
        return n == 0 ? "" : n == 1 ? hi + unit : lo + " to " + hi + unit + ", average " + sum / n;
    }
    private static boolean active() { return !WatchService.status.equals("Not connected") && !WatchService.status.startsWith("This watch"); }
    private void toggleLink() {
        if (active()) WatchService.start(this, WatchService.DISCONNECT);
        else if (!allowed()) askPermissions();
        else if (WatchService.prefs(this).getString("mac", null) == null) scan();
        else WatchService.start(this, WatchService.CONNECT);
    }
    private boolean offline() { if (WatchService.ready) return false; toast("Connect the watch first"); draw(); return true; }

    // ---- alarms
    private String alarmsDrawn = "";
    private void drawAlarms() {
        int[][] a = WatchService.alarms;
        String key = Arrays.deepToString(a);
        if (key.equals(alarmsDrawn)) return;
        alarmsDrawn = key;
        alarmBox.removeAllViews();
        boolean any = false;
        for (int i = 0; a != null && i < 4; i++) {
            if (a[i][1] == 0) continue;
            any = true;
            int n = i;
            Switch s = new Switch(this);
            s.setText(L.t(String.format(L.numbers(), "%02d:%02d   %s", a[i][3], a[i][4], days(a[i])))); s.setTextSize(17); s.setTextColor(ink); s.setMinHeight(dp(52));
            s.setChecked(a[i][0] == 1);
            s.setOnCheckedChangeListener((v, on) -> { if (offline()) return; WatchService.alarms[n][0] = on ? 1 : 0; saveAlarms(); });
            alarmBox.addView(s, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout r = row(alarmBox);
            button(r, "Time", v -> pick(a[n][3], a[n][4], (h, m) -> { a[n][3] = h; a[n][4] = m; a[n][0] = 1; saveAlarms(); }));
            button(r, "Days", v -> editDays(n));
            button(r, "Delete", v -> { WatchService.alarms[n] = new int[5]; saveAlarms(); });
        }
        if (!any) text(alarmBox, a == null ? "Connect the watch to see its alarms." : "No alarms", 15, mute);
    }
    private static String days(int[] a) {
        if (a[1] != 3 || a[2] == 0) return L.t("once");
        if ((a[2] & 127) == 127) return L.t("every day");
        StringBuilder b = new StringBuilder();
        for (int k = 1; k <= 7; k++) if ((a[2] >> k % 7 & 1) == 1) b.append(b.length() == 0 ? "" : " ").append(L.t(DAYS[k % 7]));
        return b.toString();
    }
    private void addAlarm() {
        if (offline()) return;
        if (WatchService.alarms == null) { toast("The watch has not sent its alarms yet. Tap Sync now on Home and try again."); WatchService.command(Proto.readAlarms(), "read alarms"); return; }
        int free = -1;
        for (int i = 3; i >= 0; i--) if (WatchService.alarms[i][1] == 0) free = i;
        if (free < 0) { toast("The watch holds four alarms at most"); return; }
        int n = free;
        pick(7, 0, (h, m) -> { WatchService.alarms[n] = new int[]{1, 1, 0, h, m}; saveAlarms(); editDays(n); });
    }
    private void editDays(int n) {
        int[] a = WatchService.alarms[n];
        boolean[] on = new boolean[7];
        String[] names = L.all("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday");
        for (int i = 0; i < 7; i++) on[i] = a[1] == 3 && (a[2] >> (i + 1) % 7 & 1) == 1;
        new AlertDialog.Builder(this).setTitle(L.t("Repeat on (none = once)")).setMultiChoiceItems(names, on, (d, i, v) -> on[i] = v).setPositiveButton(L.t("Save"), (d, w) -> {
            if (offline()) return;
            int bits = 0; for (int i = 0; i < 7; i++) if (on[i]) bits |= 1 << (i + 1) % 7;
            a[1] = bits == 0 ? 1 : 3; a[2] = bits; saveAlarms();
        }).setNegativeButton(L.t("Cancel"), null).show();
    }
    private void saveAlarms() {
        if (offline()) return;
        WatchService.command(Proto.alarms(WatchService.alarms), "save alarms");
        WatchService.command(Proto.readAlarms(), "read alarms");
        draw();
    }
    private interface Time { void set(int h, int m); }
    private void pick(int h, int m, Time t) { if (!offline()) new TimePickerDialog(this, (v, a, b) -> t.set(a, b), h, m, true).show(); }

    // ---- reminders and watch settings
    private static int[] or(int[] v) { return v != null && v[1] > 0 && (v[2] != v[4] || v[3] != v[5]) ? v : new int[]{v == null ? 0 : v[0], 60, 9, 0, 18, 0}; }
    private void reminder(Switch s, TextView t, int[] v) {
        s.setChecked(v != null && v[0] == 1);
        int[] r = or(v);
        t.setText(L.t(String.format(L.numbers(), "Every %d min, %02d:%02d to %02d:%02d. Tap to change", r[1], r[2], r[3], r[4], r[5])));
    }
    private void sendReminder(boolean isSit, int[] r) {
        if (offline()) return;
        if (isSit) WatchService.sit = r; else WatchService.drink = r;
        WatchService.command(Proto.write(isSit ? Proto.SIT : Proto.DRINK, r), isSit ? "sit reminder" : "drink reminder");
        draw();
    }
    private Switch remind(LinearLayout c, String s, boolean isSit) { return sw(c, s, on -> { int[] r = or(isSit ? WatchService.sit : WatchService.drink); r[0] = on ? 1 : 0; sendReminder(isSit, r); }); }
    private void editReminder(boolean isSit) {
        int[] r = or(isSit ? WatchService.sit : WatchService.drink).clone(), every = {30, 60, 90, 120, 180};
        new AlertDialog.Builder(this).setTitle(L.t(isSit ? "Remind me to move every" : "Remind me to drink every")).setItems(L.all("30 minutes", "1 hour", "1½ hours", "2 hours", "3 hours"), (d, i) -> {
            r[1] = every[i]; toast("Choose the start time");
            pick(r[2], r[3], (h, m) -> { r[2] = h; r[3] = m; toast("Choose the end time"); pick(r[4], r[5], (h2, m2) -> { r[4] = h2; r[5] = m2; r[0] = 1; sendReminder(isSit, r); }); });
        }).show();
    }
    private static boolean allDay(int[] w) { return w[2] == w[4] && w[3] == w[5] || w[2] == 0 && w[3] == 0 && w[4] == 23 && w[5] == 59; }
    private void sendWrist(int[] w) {
        if (offline()) { draw(); return; }
        WatchService.wrist = w; WatchService.command(Proto.write(Proto.WRIST, w[0], w[2], w[3], w[4], w[5]), "raise to wake"); draw();
    }
    private void editWrist() {
        new AlertDialog.Builder(this).setTitle(L.t("Raise to wake")).setItems(L.all("All day", "Only between certain hours"), (d, i) -> {
            if (i == 0) { sendWrist(new int[]{1, 0, 0, 0, 23, 59}); return; }
            int[] w = WatchService.wrist == null || allDay(WatchService.wrist) ? new int[]{1, 0, 8, 0, 22, 0} : WatchService.wrist.clone();
            toast("Choose the start time");
            pick(w[2], w[3], (h, m) -> { toast("Choose the end time"); pick(w[4], w[5], (h2, m2) -> {
                if (h == h2 && m == m2) { toast("The start and end must be different"); return; }
                sendWrist(new int[]{1, w[1], h, m, h2, m2});
            }); });
        }).show();
    }

    private static int[] medicine() { return WatchService.medicine != null ? WatchService.medicine.clone() : new int[]{0, 127, 0, 0, 0, 0, 0, 0}; }
    private static boolean anyTime(int[] m) { return m[2] + m[3] + m[4] + m[5] + m[6] + m[7] > 0; }
    private void sendMedicine(int[] m) {
        if (offline()) { draw(); return; }
        Proto.fillMedicine(m);
        WatchService.medicine = m;
        WatchService.command(Proto.medicine(m), "medicine reminder"); WatchService.command(Proto.read(Proto.CONFIG), "read watch settings"); draw();
    }
    private void editMedicine() {
        if (offline()) return;
        new AlertDialog.Builder(this).setTitle(L.t("How many times a day?")).setItems(L.all("Once", "Twice", "Three times"), (d, i) -> {
            int[] old = medicine(), m = {1, (old[1] & 127) == 0 ? 127 : old[1] & 127, 0, 0, 0, 0, 0, 0};
            medicineTime(m, old, 0, i + 1);
        }).show();
    }
    private void medicineTime(int[] m, int[] old, int at, int count) {
        if (at == count) { medicineDays(m); return; }
        int o = 2 + 2 * at; int[] usual = {8, 14, 20};
        boolean had = old[o] + old[o + 1] > 0;
        if (count > 1) toast("Time " + (at + 1) + " of " + count);
        pick(had ? old[o] : usual[at], had ? old[o + 1] : 0, (h, n) -> {
            if (h + n == 0) { toast("The watch cannot use 00:00. Choose 00:01 or 23:59."); medicineTime(m, old, at, count); return; }
            m[o] = h; m[o + 1] = n; medicineTime(m, old, at + 1, count);
        });
    }
    private void medicineDays(int[] m) {
        boolean[] on = new boolean[7];
        for (int i = 0; i < 7; i++) on[i] = (m[1] >> (i + 1) % 7 & 1) == 1;
        new AlertDialog.Builder(this).setTitle(L.t("On which days?")).setMultiChoiceItems(L.all("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"), on, (d, i, v) -> on[i] = v).setPositiveButton(L.t("Save"), (d, w) -> {
            int bits = 0; for (int i = 0; i < 7; i++) if (on[i]) bits |= 1 << (i + 1) % 7;
            if (bits == 0) { toast("Choose at least one day"); medicineDays(m); return; }
            m[1] = bits; sendMedicine(m);
        }).setNegativeButton(L.t("Cancel"), null).show();
    }

    /** {on, days before, days of period, days of cycle, hour, minute}. The watch does not report these, so the app keeps them. */
    private int[] cycle() {
        SharedPreferences p = WatchService.prefs(this);
        return new int[]{p.getInt("cycleOn", 0), p.getInt("cycleBefore", 1), p.getInt("cyclePeriod", 5), p.getInt("cycleLength", 28), p.getInt("cycleHour", 9), p.getInt("cycleMinute", 0)};
    }
    private void sendCycle(int[] w, long first) {
        if (offline()) { draw(); return; }
        WatchService.prefs(this).edit().putInt("cycleOn", w[0]).putInt("cycleBefore", w[1]).putInt("cyclePeriod", w[2]).putInt("cycleLength", w[3]).putInt("cycleHour", w[4]).putInt("cycleMinute", w[5]).putLong("cycleDay", first).apply();
        WatchService.secret(Proto.women(w, first), "cycle reminder"); draw();
    }
    private void editCycle() {
        int[] w = cycle();
        long[] first = {WatchService.prefs(this).getLong("cycleDay", LocalDate.now().toEpochDay())};
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(24), dp(10), dp(24), 0);
        TextView[] day = new TextView[1], at = new TextView[1];
        DateTimeFormatter f = L.date("dMMMMyyyy");
        day[0] = link(l, v -> {
            LocalDate a = LocalDate.ofEpochDay(first[0]);
            DatePickerDialog d = new DatePickerDialog(this, (x, y, m, n) -> { first[0] = LocalDate.of(y, m + 1, n).toEpochDay(); day[0].setText(L.t("First day of last period: $", LocalDate.ofEpochDay(first[0]).format(f))); }, a.getYear(), a.getMonthValue() - 1, a.getDayOfMonth());
            d.getDatePicker().setMaxDate(System.currentTimeMillis()); d.show();
        });
        day[0].setText(L.t("First day of last period: $", LocalDate.ofEpochDay(first[0]).format(f)));
        Spinner period = numbers(l, "Period lasts (days)", 2, 10, w[2]), length = numbers(l, "Cycle, first day to first day (days)", 20, 45, w[3]), before = numbers(l, "Remind this many days before", 1, 3, w[1]);
        at[0] = link(l, v -> new TimePickerDialog(this, (x, h, m) -> { w[4] = h; w[5] = m; at[0].setText(L.t(String.format(L.numbers(), "Remind at %02d:%02d", h, m))); }, w[4], w[5], true).show());
        at[0].setText(L.t(String.format(L.numbers(), "Remind at %02d:%02d", w[4], w[5])));
        ScrollView s = new ScrollView(this); s.addView(l);
        new AlertDialog.Builder(this).setTitle(L.t("Menstrual period")).setView(s).setPositiveButton(L.t("Save"), (d, i) -> {
            w[0] = 1; w[2] = period.getSelectedItemPosition() + 2; w[3] = length.getSelectedItemPosition() + 20; w[1] = before.getSelectedItemPosition() + 1; sendCycle(w, first[0]);
        }).setNeutralButton(L.t("Delete data"), (d, i) -> {
            if (offline()) return;       // the watch must be told too
            w[0] = 0; WatchService.secret(Proto.women(w, LocalDate.now().toEpochDay()), "cycle reminder off");
            SharedPreferences.Editor e = WatchService.prefs(this).edit();
            for (String k : new String[]{"cycleOn", "cycleBefore", "cyclePeriod", "cycleLength", "cycleHour", "cycleMinute", "cycleDay"}) e.remove(k);
            e.apply(); draw();
        }).setNegativeButton(L.t("Cancel"), null).show();
    }
    private Spinner numbers(LinearLayout to, String title, int from, int last, int now) {
        LinearLayout r = row(to); r.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(this); t.setText(L.t(title)); t.setTextSize(16); t.setTextColor(ink); r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Integer[] n = new Integer[last - from + 1]; for (int i = 0; i < n.length; i++) n[i] = from + i;
        Spinner s = new Spinner(this); s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, n)); s.setSelection(Math.max(0, Math.min(n.length - 1, now - from))); s.setContentDescription(L.t(title));
        r.addView(s, new LinearLayout.LayoutParams(dp(92), dp(48)));
        return s;
    }
    private void editGoal() {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER); e.setText(String.valueOf(WatchService.prefs(this).getInt("goal", 8000)));
        new AlertDialog.Builder(this).setTitle(L.t("Steps a day")).setView(e).setPositiveButton(L.t("Save"), (d, i) -> {
            int g; try { g = Integer.parseInt(e.getText().toString()); } catch (NumberFormatException x) { g = 0; }
            if (g < 500 || g > 100000) { toast("Enter a number from 500 to 100,000"); return; }
            if (offline()) return;
            WatchService.prefs(this).edit().putInt("goal", g).apply();
            WatchService.command(Proto.goal(g), "step goal"); draw();
        }).setNegativeButton(L.t("Cancel"), null).show();
    }
    private void choice(LinearLayout c, String title, String key, String[] names, int cmd) {
        TextView[] t = new TextView[1];
        t[0] = link(c, v -> new AlertDialog.Builder(this).setTitle(L.t(title)).setSingleChoiceItems(L.all(names), WatchService.prefs(this).getInt(key, -1), (d, i) -> {
            d.dismiss();
            if (offline()) return;
            WatchService.prefs(this).edit().putInt(key, i).apply();
            WatchService.command(Proto.write(cmd, i), title.toLowerCase(Locale.UK));
            t[0].setText(L.t(title + ": " + names[i])); draw();
        }).show());
        int now = WatchService.prefs(this).getInt(key, -1);
        t[0].setText(L.t(title + ": " + (now < 0 ? "as set on the watch" : names[now])));
    }
    private void chooseTown() {
        EditText e = new EditText(this); e.setHint(L.t("Town or city")); e.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle(L.t("Weather for")).setView(e).setPositiveButton(L.t("Search"), (d, i) -> {
            String q = e.getText().toString().trim();
            if (q.length() < 2) return;
            Weather.search(q, (names, places) -> {
                if (isFinishing() || isDestroyed()) return;
                if (names.isEmpty()) { toast("No town found. Check the spelling and the internet connection."); return; }
                new AlertDialog.Builder(this).setTitle(L.t("Which one?")).setItems(names.toArray(new String[0]), (d2, n) -> {
                    WatchService.prefs(this).edit().putString("town", names.get(n)).putString("place", places.get(n)).remove("weather").remove("weatherAt").apply();
                    Weather.update(this, true); draw();
                }).show();
            });
        }).setNegativeButton(L.t("Cancel"), null).show();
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
        if (q == 2) { draw(); return; }
        if (q == 3) {      // Android shows no question any more after two refusals: then only the phone's settings help
            boolean no = false; for (int i = 0; i < p.length; i++) no |= g[i] != PackageManager.PERMISSION_GRANTED && !shouldShowRequestPermissionRationale(p[i]);
            if (no && android.os.SystemClock.elapsedRealtime() - askedAt < 600) appInfo();
            draw(); return;
        }
        if (allowed()) scan(); else toast("Watch9 needs the Nearby devices permission to reach the watch");
    }
    private long askedAt;
    private void allow(String... p) { askedAt = android.os.SystemClock.elapsedRealtime(); requestPermissions(p, 3); }
    private boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    private void appInfo() { go(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true); }
    private boolean go(String page, boolean own) {
        try { startActivity(own ? new Intent(page, Uri.parse("package:" + getPackageName())) : new Intent(page)); return true; }
        catch (Exception e) { WatchService.log("! No such settings page: " + page); return false; }
    }
    private void background() { if (!go(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, true) && !go(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, false)) appInfo(); }

    // ---- help: a question opens its answer
    private static final String ADB = "adb shell cmd appops set com.afrousapl.watch9 ACCESS_RESTRICTED_SETTINGS allow\nadb shell cmd notification allow_listener com.afrousapl.watch9/com.afrousapl.watch9.NoticeService";
    private void help() {
        LinearLayout a = question("The watch isn't found or won't connect", "Close or uninstall the watch's original app, because the watch talks to one app at a time. Turn Bluetooth off and on, and keep the watch next to the phone.");
        button(row(a), "Permissions and setup", v -> sub(SETUP));
        a = question("Messages or calls don't reach the watch", "Allow Reading notifications in Permissions and setup. If Android says that this is a restricted setting, open App info, tap the three dots at the top and choose \"Allow restricted settings\". Then check in Notifications that the app is not turned off.");
        LinearLayout r = row(a); button(r, "Permissions and setup", v -> sub(SETUP)); button(r, "App info", v -> appInfo());
        button(row(a), "Notifications", v -> sub(NOTICES));
        a = question("\"Allow restricted settings\" is missing", "The option appears only after Android has blocked you once. If it is still missing, you can allow notification access from a computer with adb. Do this only on your own phone, or on one you look after.\n\nTurn on USB debugging in the phone's Developer options, connect the phone to the computer and run these two commands:");
        TextView code = new TextView(this); code.setText(ADB.replace("\n", "\n\n")); code.setTextSize(12); code.setTypeface(Typeface.MONOSPACE); code.setTextColor(ink); code.setTextIsSelectable(true); code.setTextDirection(View.TEXT_DIRECTION_LTR);
        code.setBackground(Ui.round(this, Ui.back(this), 12)); code.setPadding(dp(12), dp(10), dp(12), dp(10)); LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.topMargin = dp(8); a.addView(code, cp);
        button(row(a), "Copy the commands", v -> { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("adb", ADB)); toast("Copied"); });
        text(a, "Turn USB debugging off again when you are done.", 13, mute).setPadding(0, dp(8), 0, 0);
        a = question("The connection drops when the screen is off", "Allow Running in the background in Permissions and setup. Some phones also close apps by themselves. If that happens, look for the battery settings of Watch9 in App info.");
        r = row(a); button(r, "Permissions and setup", v -> sub(SETUP)); button(r, "App info", v -> appInfo());
        question("A face won't send or looks wrong", "Charge the watch to at least 30%, and leave the watch and the phone alone until it is done. Moving faces take several minutes. If a face looks wrong, hold the watch screen and pick another face.");
        a = question("The dial doesn't line up with the hands", "Choose your picture in Faces, tick Analog clock hands and tap Centre the dial. Drag the cross to the middle of the dial, then tap Put this spot in the middle.");
        button(row(a), "Faces", v -> show(3));
        a = question("The readings look wrong or are missing", "Wear the watch a little above the wrist bone, close to the skin. You can turn on Heart rate all day in Watch settings. The readings are estimates, not medical measurements.");
        button(row(a), "Watch settings", v -> sub(WATCH_SETTINGS));
        a = question("An update doesn't install", "Check the internet connection, and allow Installing updates in Permissions and setup. If it still does not work, download Watch9.apk from GitHub and open it.");
        r = row(a); button(r, "Permissions and setup", v -> sub(SETUP)); button(r, "Open GitHub", v -> web("/releases/latest"));
        a = section("Still stuck?");
        text(a, "Send a report to the developer. You don't need an account, and you can read it before it goes. Or ask on GitHub, where everyone can see it.", 15, mute);
        r = row(a); if (ReportDialog.available()) button(r, "Send a report", v -> ReportDialog.show(this)); button(r, "Ask on GitHub", v -> web("/issues"));
    }
    private LinearLayout question(String q, String answer) {
        LinearLayout c = section(null), a = new LinearLayout(this); a.setOrientation(LinearLayout.VERTICAL); a.setVisibility(View.GONE);
        TextView t = text(c, q, 16, ink); t.setTypeface(Typeface.DEFAULT_BOLD); t.setMinHeight(dp(32)); t.setGravity(Gravity.CENTER_VERTICAL);
        android.graphics.drawable.RotateDrawable next = new android.graphics.drawable.RotateDrawable();
        next.setDrawable(getDrawable(R.drawable.ic_next).mutate()); next.setTint(mute); next.setFromDegrees(0); next.setToDegrees(getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -90 : 90); t.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, next, null); t.setCompoundDrawablePadding(dp(10));
        text(a, answer, 15, mute).setPadding(0, dp(6), 0, 0); c.addView(a, new LinearLayout.LayoutParams(-1, -2));
        c.setBackground(Ui.round(this, card, 18));
        c.setOnClickListener(v -> { boolean open = a.getVisibility() != View.VISIBLE; a.setVisibility(open ? View.VISIBLE : View.GONE); next.setLevel(open ? 10000 : 0); });
        return a;
    }

    // ---- the page with all permissions
    private void setup() {
        setupBox = section("What Watch9 uses, and why");
        blockedBox = section("If Android blocks a setting");
        text(blockedBox, "Android may block notification access, because Watch9 does not come from an app store. Try to turn it on once. Then open App info, tap the three dots at the top and choose \"Allow restricted settings\".", 15, mute);
        button(row(blockedBox), "App info", v -> appInfo());
        LinearLayout c = section("Allowed without asking");
        for (int i = 0; i < SILENT.length; i += 2) { text(c, SILENT[i], 16, ink).setPadding(0, dp(i == 0 ? 0 : 10), 0, 0); text(c, SILENT[i + 1], 13, mute); }
        c = section("Changed your mind?");
        text(c, "You can take back any permission in App info. Watch9 never asks for your contacts, text messages, microphone or files.", 15, mute);
        button(row(c), "App info", v -> appInfo());
    }
    private static final String[] SILENT = {"Internet", "For app updates and faces from GitHub, the weather, and usage stats and reports if you agree to them.",
        "Start with the phone", "Connects to your watch again after a restart.",
        "Background service", "Keeps the connection going while the app is closed.",
        "Keep awake", "Keeps the phone awake while a face is being sent."};
    private final StringBuilder setupKey = new StringBuilder();
    private final List<Runnable> setupRows = new ArrayList<>();
    private int setupMissing;
    /** One line of the list. "must" lines count in the summary in Settings, the others are marked as optional. */
    private void need(String name, String why, boolean ok, boolean must, String action, Runnable fix) {
        if (!ok && must) setupMissing++;
        setupKey.append(name).append(ok).append(must).append(' ');
        setupRows.add(() -> {
            if (setupBox.getChildCount() > 1) { View d = new View(this); d.setBackgroundColor(line); setupBox.addView(d, new LinearLayout.LayoutParams(-1, dp(1))); }
            LinearLayout r = row(setupBox), t = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(0, dp(10), 0, dp(10));
            t.setOrientation(LinearLayout.VERTICAL); t.setPaddingRelative(0, 0, dp(12), 0); r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            TextView n = text(t, name, 16, ink); if (!must) n.setText(n.getText() + "  ·  " + L.t("optional"));
            text(t, why, 13, mute);
            if (ok) { TextView y = new TextView(this); y.setText("✓"); y.setTextSize(22); y.setTextColor(accent); y.setTypeface(Typeface.DEFAULT_BOLD); y.setContentDescription(L.t("Allowed")); y.setPadding(dp(8), 0, dp(8), 0); r.addView(y); }
            else { Button b = Ui.button(this, action, must, v -> fix.run()); b.setPadding(dp(14), dp(6), dp(14), dp(6)); b.setContentDescription(L.t(action) + ": " + L.t(name)); r.addView(b, new LinearLayout.LayoutParams(-2, -2)); }
        });
    }
    private void drawSetup(boolean notices) {
        SharedPreferences p = WatchService.prefs(this); PackageManager pm = getPackageManager();
        setupKey.setLength(0); setupRows.clear(); setupMissing = 0;
        if (Build.VERSION.SDK_INT >= 31) need("Nearby devices", "Finds your watch and connects to it. Watch9 cannot work without it.", allowed(), true, "Allow", () -> allow(needed()));
        else {
            boolean place = getSystemService(android.location.LocationManager.class).isLocationEnabled();
            need("Location", "Finds your watch. On this Android version a Bluetooth search needs Location, and Location must also be turned on. Watch9 never reads where you are.", allowed() && place, true, allowed() ? "Turn on" : "Allow",
                    () -> { if (allowed()) go(Settings.ACTION_LOCATION_SOURCE_SETTINGS, false); else allow(needed()); });
        }
        BluetoothAdapter ad = getSystemService(BluetoothManager.class).getAdapter();
        need("Bluetooth", "The phone and the watch talk over Bluetooth, so it must be on.", ad != null && ad.isEnabled(), true, "Turn on", () -> go(Settings.ACTION_BLUETOOTH_SETTINGS, false));
        need("Reading notifications", "Shows messages and calls on the watch. You choose which apps. The text goes only to your watch.", notices, p.getBoolean("forward", true), "Allow", this::noticeAccess);
        need("Running in the background", "Stops Android from closing the connection when the screen is off.", getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()), !p.getBoolean("sleepOk", false), "Allow", this::background);
        need("Showing notifications", "Shows the connection, finished updates, and a message when you use Find phone or the camera on the watch.", getSystemService(android.app.NotificationManager.class).areNotificationsEnabled(), false, "Allow", () -> {
            if (Build.VERSION.SDK_INT >= 33 && !has(Manifest.permission.POST_NOTIFICATIONS)) { allow(Manifest.permission.POST_NOTIFICATIONS); return; }
            try { startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())); } catch (Exception e) { appInfo(); }
        });
        if (pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) need("Phone calls", "Only for rejecting a call from the watch. Also turn on \"Reject calls from the watch\" in Calls.", has(Manifest.permission.ANSWER_PHONE_CALLS), false, "Allow", () -> allow(Manifest.permission.ANSWER_PHONE_CALLS));
        if (pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) need("Camera", "Only for taking a photo from the watch. The photos stay on your phone.", has(Manifest.permission.CAMERA), false, "Allow", () -> allow(Manifest.permission.CAMERA));
        need("Installing updates", "Installs new versions of Watch9, and other apps that you choose in More apps, always after asking you.", pm.canRequestPackageInstalls(), false, "Allow", () -> go(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, true));
        setupOn.setText(L.t(setupMissing == 0 ? "All set" : "Needs attention: " + setupMissing));
        blockedBox.setVisibility(Build.VERSION.SDK_INT >= 33 && !notices ? View.VISIBLE : View.GONE);
        if (setupDrawn.contentEquals(setupKey)) return;
        setupDrawn = setupKey.toString();
        setupBox.removeViews(1, setupBox.getChildCount() - 1); for (Runnable x : setupRows) x.run();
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
        scanDialog = new AlertDialog.Builder(this).setTitle(L.t("Looking for watches…")).setAdapter(names, (d, i) -> {
            WatchService.prefs(this).edit().putString("mac", macs.get(i)).apply();
            WatchService.log("Chosen: " + names.getItem(i).replace('\n', ' '));
            WatchService.info.clear(); WatchService.features.clear(); WatchService.alarms = null; WatchService.medicine = null; WatchService.sit = WatchService.drink = WatchService.wrist = null;
            stopScan(); WatchService.start(this, WatchService.CONNECT);
        }).setNegativeButton(L.t("Cancel"), null).setOnDismissListener(d -> stopScan()).create();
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
        WatchService.ui.postDelayed(() -> { if (mine == scanDialog && scanning != null) { stopScan(); mine.setTitle(L.t(macs.isEmpty() ? "No devices found" : "Choose your watch")); } }, 20_000);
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
        new AlertDialog.Builder(this).setTitle(L.t("Send notifications from")).setMultiChoiceItems(pk, on, (d, i, v) -> { if (v) blocked.remove(pk[i]); else blocked.add(pk[i]); })
                .setPositiveButton(L.t("Save"), (d, i) -> p.edit().putStringSet("blocked", blocked).apply()).setNegativeButton(L.t("Cancel"), null).show();
    }

    // ---- small view helpers
    private int dp(int v) { return Ui.dp(this, v); }
    private void toast(String s) { Toast.makeText(this, L.t(s), Toast.LENGTH_LONG).show(); }
    private LinearLayout section(String title) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(); g.setColor(card); g.setCornerRadius(dp(18));
        l.setBackground(g); l.setPadding(dp(16), dp(14), dp(16), dp(12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(12);
        page.addView(l, p);
        if (title != null) { TextView t = text(l, title, 17, ink); t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, 0, 0, dp(6)); }
        return l;
    }
    private TextView text(LinearLayout to, String s, int size, int color) {
        TextView t = new TextView(this); t.setText(L.t(s)); t.setTextSize(size); t.setTextColor(color); t.setLineSpacing(0, 1.15f);
        to.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }
    private TextView link(LinearLayout to, View.OnClickListener a) {
        TextView t = text(to, "", 16, accent); t.setMinHeight(dp(48)); t.setGravity(Gravity.CENTER_VERTICAL); t.setOnClickListener(a);
        return t;
    }
    private TextView tile(LinearLayout to, String name) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        text(l, name, 13, mute);
        TextView v = text(l, "–", 17, ink); v.setTypeface(Typeface.DEFAULT_BOLD);
        to.addView(l, new LinearLayout.LayoutParams(0, -2, 1));
        return v;
    }
    private ChartView chart(LinearLayout to, boolean bars, int color) { ChartView v = new ChartView(this, bars, color, mute, line); to.addView(v, new LinearLayout.LayoutParams(-1, dp(150))); return v; }
    private WeekView weekly(LinearLayout to, int color, double base) { WeekView v = new WeekView(this, color, mute, line, base); to.addView(v, new LinearLayout.LayoutParams(-1, dp(170))); return v; }
    private LinearLayout row(LinearLayout to) { LinearLayout r = new LinearLayout(this); r.setBaselineAligned(false); r.setPadding(0, dp(6), 0, 0); to.addView(r, new LinearLayout.LayoutParams(-1, -2)); return r; }
    private Button button(LinearLayout to, String s, View.OnClickListener a) {
        Button b = Ui.button(this, s, false, a);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.setMargins(dp(3), 0, dp(3), 0); to.addView(b, p);
        return b;
    }
    private interface OnOff { void set(boolean on); }
    /** The action runs only when the user moves the switch, not when draw() fills it in. */
    private Switch sw(LinearLayout to, String s, OnOff a) {
        Switch w = new Switch(this); w.setText(L.t(s)); w.setTextSize(16); w.setTextColor(ink); w.setMinHeight(dp(48));
        w.setOnCheckedChangeListener((v, on) -> { if (!filling) a.set(on); });
        to.addView(w, new LinearLayout.LayoutParams(-1, -2));
        return w;
    }
    private void pref(LinearLayout to, String s, String key, boolean def) {
        filling = true;
        sw(to, s, on -> { WatchService.prefs(this).edit().putBoolean(key, on).apply(); later(); }).setChecked(WatchService.prefs(this).getBoolean(key, def));
        filling = false;
    }
}
