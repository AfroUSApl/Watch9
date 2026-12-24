package com.afrousapl.watch9;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** The faces that were sent before: send one again exactly as it was, or open it in the editor with all its settings. */
public class SentFaces extends Base {
    private List<History.Item> items = new ArrayList<>();
    private TextView note;
    private ProgressBar bar;
    private int ink, mute, card;
    private History.Item saving;
    private final WatchService.FaceProgress progress = (percent, text) -> {
        note.setText(L.t(text)); bar.setProgress(Math.max(0, percent)); bar.setVisibility(percent < 0 || percent == 100 ? View.GONE : View.VISIBLE);
        if (percent < 0 || percent == 100) WatchService.ui.postDelayed(this::load, 800);
    };
    private final BaseAdapter adapter = new BaseAdapter() {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean areAllItemsEnabled() { return false; }
        @Override public boolean isEnabled(int i) { return false; }
        @Override public View getView(int i, View v, ViewGroup g) { return cell(items.get(i), i == 0); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(L.t("Sent faces"));
        boolean dark = Ui.dark(this);
        ink = dark ? 0xFFE8EDEA : 0xFF1C2320; mute = dark ? 0xFF9AA69F : 0xFF5D6862; card = Ui.card(this);
        LinearLayout root = new LinearLayout(this); root.setBaselineAligned(false);
        root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(12), dp(8), dp(12), 0); root.setBackgroundColor(Ui.back(this));
        note = new TextView(this); note.setTextSize(15); note.setTextColor(mute); note.setPadding(dp(4), 0, dp(4), dp(8)); root.addView(note, new LinearLayout.LayoutParams(-1, -2));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); bar.setMax(100); bar.setVisibility(View.GONE); root.addView(bar, new LinearLayout.LayoutParams(-1, dp(16)));
        LinearLayout r = new LinearLayout(this); r.setBaselineAligned(false); root.addView(r, new LinearLayout.LayoutParams(-1, -2));
        add(r, "Back up all", v -> {
            if (items.isEmpty()) { toast("There is nothing to back up yet"); return; }
            try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip").putExtra(Intent.EXTRA_TITLE, "Watch9_faces_" + new SimpleDateFormat("yyyy-MM-dd", Locale.UK).format(new Date()) + ".zip"), 1); }
            catch (ActivityNotFoundException e) { toast("No file picker on this phone"); }
        });
        add(r, "Restore", v -> {
            try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 2); }
            catch (ActivityNotFoundException e) { toast("No file picker on this phone"); }
        });
        GridView g = new GridView(this);
        g.setNumColumns(2); g.setHorizontalSpacing(dp(12)); g.setVerticalSpacing(dp(12)); g.setPadding(0, dp(12), 0, dp(20)); g.setClipToPadding(false); g.setSelector(new android.graphics.drawable.ColorDrawable(0)); g.setAdapter(adapter);
        root.addView(g, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }
    @Override protected void onResume() { super.onResume(); WatchService.faceListener = progress; load(); }
    @Override protected void onPause() { super.onPause(); if (WatchService.faceListener == progress) WatchService.faceListener = null; }
    private int dp(int v) { return Ui.dp(this, v); }
    private void toast(String s) { Toast.makeText(this, L.t(s), Toast.LENGTH_LONG).show(); }
    private void add(LinearLayout to, String s, View.OnClickListener a) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.setMargins(dp(3), 0, dp(3), 0); to.addView(Ui.narrow(Ui.button(this, s, false, a)), p); }
    private void load() {
        if (isFinishing() || isDestroyed()) return;
        items = History.all(this); adapter.notifyDataSetChanged();
        if (!WatchService.sendingFace()) note.setText(L.first(L.t(items.isEmpty() ? "Every face you send from now on is kept here, so you can send it again. The watch cannot give back the faces that are already on it."
                : (items.size() == 1 ? "1 face" : items.size() + " faces") + ". The newest " + History.MOST + " are kept.")));
    }
    private View cell(History.Item t, boolean newest) {
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable g = new GradientDrawable(); g.setColor(card); g.setCornerRadius(dp(18)); box.setBackground(g);
        ImageView im = new ImageView(this); im.setImageBitmap(BitmapFactory.decodeFile(t.preview().getPath())); im.setScaleType(ImageView.ScaleType.CENTER_CROP); im.setContentDescription(t.name());
        g = new GradientDrawable(); g.setColor(Color.BLACK); g.setCornerRadius(dp(26)); im.setBackground(g); im.setClipToOutline(true);
        box.addView(im, new LinearLayout.LayoutParams(-1, dp(180)));
        TextView n = new TextView(this); n.setText(t.name()); n.setTextSize(14); n.setTextColor(ink); n.setSingleLine(true); n.setEllipsize(TextUtils.TruncateAt.END); n.setPadding(0, dp(6), 0, 0); box.addView(n);
        TextView d = new TextView(this); d.setText(L.t((newest ? L.t("Sent last") + L.comma() : "") + new SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(L.locale(), "dMMMHHmm"), L.locale()).format(new Date(t.time)))); d.setTextSize(12); d.setTextColor(mute); d.setSingleLine(true); d.setPadding(0, 0, 0, dp(8)); box.addView(d);
        box.addView(Ui.button(this, "Send again", true, v -> send(t)), new LinearLayout.LayoutParams(-1, -2));
        LinearLayout r = new LinearLayout(this); r.setBaselineAligned(false); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(6); box.addView(r, p);
        if (t.settings() != null) add(r, "Edit", v -> startActivity(new Intent(this, FaceActivity.class).putExtra("sent", t.dir.getName())));
        add(r, "More", v -> more(t));
        return box;
    }
    private void send(History.Item t) {
        if (WatchService.sendingFace()) { toast("Another face is being sent"); return; }
        if (!WatchService.ready) { toast("Connect the watch first"); return; }
        byte[] f; Bitmap m = BitmapFactory.decodeFile(t.preview().getPath());
        try { f = t.face(); } catch (IOException e) { toast("The file could not be read"); return; }
        String bad = History.problem(f, WatchService.screen);
        if (bad != null || m == null) { toast(bad != null ? bad + " It was not sent." : "The file could not be read"); return; }
        new AlertDialog.Builder(this).setTitle(L.t("Send $ again?", t.name())).setMessage(L.t("It goes to the watch exactly as before (" + f.length / 1024 + " KB). Keep the watch next to the phone and leave both alone until it is done."))
                .setPositiveButton(L.t("Send"), (d, i) -> WatchService.sendFace(f, new History.Draft(t.name(), f, m, m.getWidth(), m.getHeight()))).setNegativeButton(L.t("Cancel"), null).show();
    }
    private void more(History.Item t) {
        boolean file;
        try { file = NativeFace.looksLike(t.face()); } catch (IOException e) { file = false; }
        List<String> l = new ArrayList<>(Arrays.asList("Rename", "Delete")); if (file) l.add("Save as .bin file");
        new AlertDialog.Builder(this).setTitle(t.name()).setItems(L.all(l.toArray(new String[0])), (d, i) -> {
            if (i == 0) {
                EditText e = new EditText(this); e.setText(t.name()); e.setSingleLine(true); e.setSelectAllOnFocus(true);
                new AlertDialog.Builder(this).setTitle(L.t("Name")).setView(e).setPositiveButton(L.t("Save"), (x, y) -> { String s = Proto.cut(e.getText().toString().trim(), 60); if (!s.isEmpty()) try { t.rename(s); } catch (IOException z) { toast("Could not save the name"); } load(); }).setNegativeButton(L.t("Cancel"), null).show();
            } else if (i == 1) new AlertDialog.Builder(this).setMessage(L.t("Delete $ from the phone? The watch is not changed.", t.name())).setPositiveButton(L.t("Delete"), (x, y) -> { History.remove(t.dir); load(); }).setNegativeButton(L.t("Cancel"), null).show();
            else { saving = t; try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE, t.name().replaceAll("[^\\p{L}\\p{N} ._-]", "_") + ".bin"), 3); } catch (ActivityNotFoundException e) { toast("No file picker on this phone"); } }
        }).show();
    }
    @Override protected void onActivityResult(int q, int res, Intent i) {
        if (res != RESULT_OK || i == null || i.getData() == null) return;
        Uri u = i.getData(); History.Item t = saving;
        toast("One moment…");
        new Thread(() -> {
            String s;
            try {
                if (q == 2) try (InputStream in = getContentResolver().openInputStream(u)) { int n = History.restore(this, in); s = n == 0 ? "Nothing new in this file" : n == 1 ? "1 face restored" : n + " faces restored"; }
                else try (OutputStream o = getContentResolver().openOutputStream(u)) { if (q == 1) s = History.backup(this, o) + " faces saved"; else if (t != null) { o.write(t.face()); s = "Saved"; } else s = "Try again"; }
            } catch (Exception e) { WatchService.log("! Sent faces: " + e); s = q == 2 ? "This file could not be read" : "Could not save the file"; }
            String say = s;
            runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) { toast(say); load(); } });
        }).start();
    }
}
