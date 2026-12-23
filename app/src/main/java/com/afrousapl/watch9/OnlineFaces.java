package com.afrousapl.watch9;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Faces from the "Faces" folder on GitHub. A face file is fetched when it comes on screen, and its picture is drawn from the file itself. */
public class OnlineFaces extends Activity {
    private static final String REPO = "https://api.github.com/repos/AfroUSApl/Watch9/contents";
    /** Changed by the screenshot test only. */
    static String folder = "Faces", branch = "main";
    private static final int WAITING = 0, LOADING = 1, READY = 2, BAD = 3, FAILED = 4;

    private static final class Item { String name, sha, url; long size; int state; boolean newer, adding; }
    private final List<Item> items = new ArrayList<>();
    private final LruCache<String, Bitmap> pictures = new LruCache<>(40);
    private final ExecutorService work = Executors.newFixedThreadPool(3);
    private Map<String, File> have = new HashMap<>();
    private TextView note;
    private GridView grid;
    private Button again;
    private int ink, mute, card;
    private boolean listing;

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean areAllItemsEnabled() { return false; }
        @Override public boolean isEnabled(int i) { return false; }
        @Override public View getView(int i, View v, ViewGroup g) { Cell c = v == null ? new Cell() : (Cell) v.getTag(); c.show(items.get(i)); return c.box; }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("Faces from GitHub"); Ui.bars(this);
        boolean dark = Ui.dark(this);
        ink = dark ? 0xFFE8EDEA : 0xFF1C2320; mute = dark ? 0xFF9AA69F : 0xFF5D6862; card = dark ? 0xFF1B211E : Color.WHITE;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(12), dp(8), dp(12), 0); root.setBackgroundColor(dark ? 0xFF121614 : 0xFFF4F5F3);
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        note = new TextView(this); note.setTextSize(15); note.setTextColor(mute); top.addView(note, new LinearLayout.LayoutParams(0, -2, 1));
        again = Ui.button(this, "Refresh", false, v -> list());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.leftMargin = dp(10); again.setPadding(dp(16), dp(6), dp(16), dp(6)); top.addView(again, p);
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));
        grid = new GridView(this);
        grid.setNumColumns(2); grid.setHorizontalSpacing(dp(12)); grid.setVerticalSpacing(dp(12)); grid.setPadding(0, dp(12), 0, dp(20)); grid.setClipToPadding(false); grid.setSelector(new android.graphics.drawable.ColorDrawable(0)); grid.setAdapter(adapter);
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        list();
    }
    @Override protected void onResume() { super.onResume(); have = Faces.downloaded(this); adapter.notifyDataSetChanged(); }
    @Override protected void onDestroy() { super.onDestroy(); work.shutdownNow(); }
    private int dp(int v) { return Ui.dp(this, v); }
    private void ui(Runnable r) { runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) r.run(); }); }
    private File store() { File d = new File(getCacheDir(), "online"); d.mkdirs(); return d; }

    // ---- the list
    private void list() {
        if (listing) return;
        listing = true; again.setEnabled(false); note.setText("Looking on GitHub…");
        work.execute(() -> {
            String problem = null;
            List<Item> l = new ArrayList<>();
            File saved = new File(store(), "list.json");
            try {
                byte[] j = fetchList();
                l = read(j);
                if (branch.equals("main")) try (OutputStream o = new FileOutputStream(saved)) { o.write(j); } catch (IOException ignored) {}
                tidy(l);
            } catch (Exception e) {
                if (isDestroyed()) return;
                WatchService.log("! Faces on GitHub: " + e);
                String m = String.valueOf(e.getMessage());
                problem = m.endsWith("403") || m.endsWith("429") ? "GitHub allows only so many checks an hour. Try again a little later." : "No answer from GitHub. Check the internet connection.";
                try { l = read(Files.readAllBytes(saved.toPath())); problem += " This is the list from last time."; } catch (Exception ignored) {}
            }
            List<Item> found = l; String bad = problem;
            WatchService.log("Faces on GitHub: " + found.size());
            ui(() -> {
                listing = false; again.setEnabled(true);
                items.clear(); items.addAll(found); have = Faces.downloaded(this); adapter.notifyDataSetChanged();
                note.setText(bad != null ? bad : found.isEmpty() ? "No faces yet. Upload .bin files to the Faces folder on GitHub and they will show up here." : found.size() == 1 ? "1 face" : found.size() + " faces");
            });
        });
    }
    /** The folder's list. The name may be written in small or capital letters. A missing folder is an empty list. */
    private static byte[] fetchList() throws Exception {
        try { return Updater.get(REPO + "/" + folder + "?ref=" + branch, 5_000_000); }
        catch (IOException e) { if (!String.valueOf(e.getMessage()).endsWith("404")) throw e; }
        JSONArray a = new JSONArray(new String(Updater.get(REPO + "?ref=" + branch, 5_000_000), StandardCharsets.UTF_8));
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            if (o.getString("type").equals("dir") && o.getString("name").equalsIgnoreCase(folder)) return Updater.get(REPO + "/" + android.net.Uri.encode(o.getString("name")) + "?ref=" + branch, 5_000_000);
        }
        return "[]".getBytes(StandardCharsets.UTF_8);
    }
    private static List<Item> read(byte[] json) throws JSONException {
        List<Item> l = new ArrayList<>();
        JSONArray a = new JSONArray(new String(json, StandardCharsets.UTF_8));
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i);
            Item t = new Item();
            t.name = o.getString("name"); t.size = o.optLong("size"); t.sha = o.getString("sha"); t.url = o.optString("download_url");
            if (!o.getString("type").equals("file") || !t.name.toLowerCase(Locale.ROOT).endsWith(".bin") || !t.sha.matches("[0-9a-f]{40,64}") || !t.url.startsWith("https://raw.githubusercontent.com/")) continue;
            t.name = t.name.substring(0, t.name.length() - 4);
            if (t.size > 5_000_000) t.state = BAD;
            l.add(t);
        }
        l.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
        return l;
    }
    /** Forgets fetched files that are no longer in the folder. */
    private void tidy(List<Item> l) {
        Set<String> keep = new HashSet<>(); keep.add("list.json");
        for (Item t : l) { keep.add(t.sha + ".bin"); keep.add(t.sha + ".png"); }
        File[] f = store().listFiles();
        if (f != null) for (File x : f) if (!keep.contains(x.getName())) x.delete();
    }

    // ---- one face
    /** The face file, from the phone if it was fetched before. Its fingerprint must match the one in the list. */
    private byte[] bytes(Item t) throws Exception {
        File f = new File(store(), t.sha + ".bin");
        if (f.exists()) { byte[] b = Files.readAllBytes(f.toPath()); if (matches(b, t.sha)) return b; f.delete(); }
        byte[] b = Updater.get(t.url, 5_000_000);
        if (!matches(b, t.sha)) throw new IOException("the download is damaged");
        File part = File.createTempFile("part", null, store());
        try (OutputStream o = new FileOutputStream(part)) { o.write(b); }
        part.renameTo(f);
        return b;
    }
    private static boolean matches(byte[] b, String sha) throws Exception {
        MessageDigest d = MessageDigest.getInstance(sha.length() == 40 ? "SHA-1" : "SHA-256");
        d.update(("blob " + b.length + "\0").getBytes(StandardCharsets.US_ASCII));
        StringBuilder s = new StringBuilder();
        for (byte x : d.digest(b)) s.append(String.format("%02x", x & 255));
        return s.toString().equals(sha);
    }
    private void load(Item t) {
        t.state = LOADING;
        work.execute(() -> {
            int st; Bitmap m = null; boolean newer = false;
            try {
                byte[] b = bytes(t);
                if (NativeFace.looksLike(b)) {
                    NativeFace n = NativeFace.read(b);
                    if (n != null) { newer = n.newer; m = Bitmap.createBitmap(n.frames[0], n.width, n.height, Bitmap.Config.ARGB_8888); }
                } else { FaceFile f = FaceFile.read(b); if (f != null) m = Bitmap.createBitmap(f.preview, f.width, f.height, Bitmap.Config.ARGB_8888); }
                st = m == null ? BAD : READY;
                if (m == null) WatchService.log("! Face on GitHub not understood: " + t.name);
            } catch (Exception e) { if (isDestroyed()) return; WatchService.log("! Face from GitHub, " + t.name + ": " + e); st = FAILED; }
            int state = st; Bitmap pic = m; boolean nw = newer;
            ui(() -> { t.state = state; t.newer = nw; if (pic != null) pictures.put(t.sha, pic); adapter.notifyDataSetChanged(); });
        });
    }
    private void add(Item t) {
        t.adding = true; adapter.notifyDataSetChanged();
        work.execute(() -> {
            String e;
            try { e = Faces.add(this, t.name + ".bin", bytes(t), t.sha); } catch (Exception x) { WatchService.log("! Face from GitHub, " + t.name + ": " + x); e = t.name + ": could not be downloaded. Check the internet connection and try again."; }
            String bad = e; Map<String, File> now = Faces.downloaded(this);
            ui(() -> { t.adding = false; have = now; adapter.notifyDataSetChanged(); Toast.makeText(this, bad == null ? t.name + " added to your faces" : bad, Toast.LENGTH_LONG).show(); });
        });
    }

    private final class Cell {
        final LinearLayout box = new LinearLayout(OnlineFaces.this);
        final ImageView picture = new ImageView(OnlineFaces.this);
        final TextView wait = label(14), name = label(14), more = label(12);
        final Button button = Ui.button(OnlineFaces.this, "", true, null);
        Cell() {
            box.setTag(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(12), dp(12), dp(12), dp(12));
            GradientDrawable g = new GradientDrawable(); g.setColor(card); g.setCornerRadius(dp(18)); box.setBackground(g);
            FrameLayout f = new FrameLayout(OnlineFaces.this);
            g = new GradientDrawable(); g.setColor(Color.BLACK); g.setCornerRadius(dp(26)); f.setBackground(g); f.setClipToOutline(true);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP); f.addView(picture, new FrameLayout.LayoutParams(-1, -1));
            wait.setTextColor(0xFFC8D0CB); wait.setGravity(Gravity.CENTER); wait.setPadding(dp(12), 0, dp(12), 0); f.addView(wait, new FrameLayout.LayoutParams(-1, -1));
            box.addView(f, new LinearLayout.LayoutParams(-1, dp(180)));
            name.setTextColor(ink); name.setSingleLine(true); name.setEllipsize(TextUtils.TruncateAt.END); name.setPadding(0, dp(6), 0, 0); box.addView(name);
            more.setTextColor(mute); more.setSingleLine(true); more.setPadding(0, 0, 0, dp(8)); box.addView(more);
            box.addView(button, new LinearLayout.LayoutParams(-1, -2));
        }
        private TextView label(int size) { TextView t = new TextView(OnlineFaces.this); t.setTextSize(size); return t; }
        void show(Item t) {
            Bitmap m = pictures.get(t.sha);
            if (t.state == WAITING || t.state == READY && m == null) load(t);
            File mine = have.get(t.sha);
            picture.setImageBitmap(m); picture.setContentDescription(t.name);
            wait.setText(m != null ? "" : t.state == BAD ? "This file is not a face the app can read" : t.state == FAILED ? "Could not be fetched" : "Loading…");
            name.setText(t.name);
            more.setText(t.newer ? "May show noise on this watch" : t.size >= 1_000_000 ? String.format(Locale.UK, "%.1f MB", t.size / 1e6) : Math.max(1, t.size / 1000) + " KB");
            button.setEnabled(t.state != BAD && !t.adding && (m != null || t.state == FAILED)); button.setAlpha(button.isEnabled() ? 1 : .45f);
            button.setText(t.adding ? "Adding…" : mine != null ? "Use" : t.state == FAILED ? "Try again" : "Download");
            button.setOnClickListener(v -> {
                if (mine != null) startActivity(new Intent(OnlineFaces.this, FaceActivity.class).putExtra("face", mine.getPath()));
                else if (t.state == FAILED) { load(t); adapter.notifyDataSetChanged(); }
                else add(t);
            });
        }
    }
}
