package com.afrousapl.watch9;

import android.app.*;
import android.graphics.Typeface;
import android.os.Build;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;

/** "Send a report": only when somebody presses Send, and they can read it first. */
final class ReportDialog {
    private static boolean sending;
    private static long last;
    static boolean available() { return !Report.FORM.isEmpty() || WatchService.pretend != null; }

    static void show(Activity a) {
        if (sending) { toast(a, "Sending…"); return; }
        String number = Integer.toHexString(new java.security.SecureRandom().nextInt() | 0x10000000).toUpperCase(Locale.ROOT);
        String log = text(a);
        LinearLayout l = new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL); int d = Ui.dp(a, 22); l.setPadding(d, Ui.dp(a, 10), d, 0);
        EditText what = new EditText(a); what.setHint(L.t("What went wrong? (optional)")); what.setMinLines(2); what.setMaxLines(5);
        what.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        what.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2000)}); l.addView(what);
        TextView t = new TextView(a); t.setPadding(0, Ui.dp(a, 10), 0, 0); t.setTextSize(15);
        t.setText(L.t("Sends the app's log, your phone model, Android version and the watch's firmware to the developer through Google Forms.") + "\n\n"
                + L.t("Health readings, messages, app and face names, your town and the watch's address are taken out. No account is needed.")); l.addView(t);
        ScrollView s = new ScrollView(a); s.addView(l);
        AlertDialog b = new AlertDialog.Builder(a).setTitle(L.t("Send a report?")).setView(s).setPositiveButton(L.t("Send"), (x, w) -> send(a, number, full(number, what, log)))
                .setNegativeButton(L.t("Cancel"), null).setNeutralButton(L.t("Read it first"), null).show();
        b.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> read(a, full(number, what, log)));
    }
    private static String full(String number, EditText what, String log) {
        String w = what.getText().toString().trim();
        return Report.fit("Report " + number + (w.isEmpty() ? "" : "\nMessage: " + w), log);
    }
    private static String text(Activity a) {
        List<String> names = new ArrayList<>();
        for (File f : Faces.all(a)) names.add(Faces.name(f));
        for (History.Item i : History.all(a)) names.add(i.name());
        String town = WatchService.prefs(a).getString("town", null);
        if (town != null) names.addAll(Arrays.asList(town.split(", ")));
        names.add(Settings.Global.getString(a.getContentResolver(), Settings.Global.DEVICE_NAME)); names.add(WatchService.info.get("Hardware code"));
        names.removeIf(n -> n == null || n.equals(Build.MODEL));
        StringBuilder h = new StringBuilder("Watch9 v" + Updater.versionName(a) + ", language " + L.locale().getLanguage() + "\n" + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + "\nStatus: " + WatchService.status);
        for (String k : new String[]{"Firmware", "UI version", "Battery"}) h.append('\n').append(k).append(": ").append(WatchService.info.get(k));
        for (Map.Entry<String, String> e : WatchService.features.entrySet()) h.append('\n').append(e.getKey()).append(": ").append(e.getValue());
        return h + "\n\n" + Report.clean(AppLog.all(), names);
    }
    private static void read(Activity a, String text) {
        TextView t = new TextView(a); t.setText(text); t.setTypeface(Typeface.MONOSPACE); t.setTextSize(11); t.setTextIsSelectable(true); t.setTextDirection(View.TEXT_DIRECTION_LTR); int d = Ui.dp(a, 16); t.setPadding(d, d, d, d);
        ScrollView s = new ScrollView(a); s.addView(t);
        new AlertDialog.Builder(a).setTitle(L.t("This will be sent")).setView(s).setPositiveButton(L.t("Close"), null).show();
    }
    private static void send(Activity a, String number, String text) {
        if (System.currentTimeMillis() - last < 30_000) { toast(a, "A report was just sent. Please wait a moment."); return; }
        sending = true; toast(a, "Sending…");
        new Thread(() -> {
            boolean good = false;
            try { if (WatchService.pretend == null) post(text); good = true; } catch (Exception e) { WatchService.log("! Report: " + e); }
            boolean ok = good;
            WatchService.ui.post(() -> {
                sending = false; if (ok) last = System.currentTimeMillis();
                if (a.isFinishing() || a.isDestroyed()) return;
                new AlertDialog.Builder(a).setTitle(L.t(ok ? "Report sent, thank you" : "The report could not be sent"))
                        .setMessage(ok ? L.t("Report number: $", number) + "\n\n" + L.t("If you also write on GitHub, please mention this number.") : L.t("Check the internet connection and try again.")).setPositiveButton(L.t("OK"), null).show();
            });
        }).start();
    }
    private static void post(String text) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(Report.FORM).openConnection();
        h.setConnectTimeout(15_000); h.setReadTimeout(30_000); h.setInstanceFollowRedirects(false);   // a closed form, or one that wants a sign-in, sends us elsewhere
        try {
            byte[] b = (Report.FIELD + "=" + URLEncoder.encode(text, "UTF-8")).getBytes("US-ASCII");
            h.setRequestMethod("POST"); h.setDoOutput(true); h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded"); h.setFixedLengthStreamingMode(b.length);
            try (OutputStream o = h.getOutputStream()) { o.write(b); }
            if (h.getResponseCode() != 200) throw new IOException("the form answered " + h.getResponseCode());
        } finally { h.disconnect(); }
    }
    private static void toast(Activity a, String s) { Toast.makeText(a, L.t(s), Toast.LENGTH_LONG).show(); }
    private ReportDialog() {}
}
