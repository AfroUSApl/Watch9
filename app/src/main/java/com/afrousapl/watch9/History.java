package com.afrousapl.watch9;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** Every face that reached the watch: the exact bytes that were sent, how it looks, and what is needed to edit it again.
 * The watch cannot give a face back, so this is the only copy. One folder for each: face.bin, preview.png, info.json, and 0.png, 1.png … without the clock. */
final class History {
    static final int MOST = 40;
    static File dir(Context c) { File d = new File(c.getFilesDir(), "sent"); d.mkdirs(); return d; }

    /** A face on its way to the watch. It is kept only after the watch says that it arrived. */
    static final class Draft {
        final JSONObject info = new JSONObject();
        byte[] face; Bitmap preview; Bitmap[] pictures = {};
        Draft(String name, byte[] face, Bitmap preview, int w, int h) {
            this.face = face; this.preview = preview;
            put(info, "v", 1); put(info, "name", name); put(info, "w", w); put(info, "h", h);
        }
    }
    static final class Item {
        final File dir; final JSONObject info; final long time;
        private Item(File d) throws Exception { dir = d; info = new JSONObject(new String(Files.readAllBytes(new File(d, "info.json").toPath()), StandardCharsets.UTF_8)); time = info.optLong("time"); }
        String name() { return info.optString("name", "Face"); }
        File preview() { return new File(dir, "preview.png"); }
        File picture(int n) { return new File(dir, n + ".png"); }
        int pictures() { int n = 0; while (picture(n).exists()) n++; return n; }
        /** The settings of the editor, or null for a complete face that is sent as it is. */
        JSONObject settings() { return pictures() == 0 ? null : info.optJSONObject("settings"); }
        byte[] face() throws IOException { return Files.readAllBytes(new File(dir, "face.bin").toPath()); }
        void rename(String n) throws IOException { put(info, "name", n); write(new File(dir, "info.json"), info.toString().getBytes(StandardCharsets.UTF_8)); }
    }
    static void put(JSONObject o, String k, Object v) { try { o.put(k, v); } catch (JSONException e) { throw new IllegalArgumentException(e); } }

    static synchronized List<Item> all(Context c) {
        List<Item> l = new ArrayList<>();
        File[] a = dir(c).listFiles(File::isDirectory);
        if (a != null) for (File d : a) if (d.getName().matches("\\d{10,16}")) try { l.add(new Item(d)); } catch (Exception e) { WatchService.log("! Sent face " + d.getName() + " cannot be read: " + e); }
        l.sort((x, y) -> Long.compare(y.time, x.time));
        return l;
    }
    static Item find(Context c, String id) { for (Item i : all(c)) if (i.dir.getName().equals(id)) return i; return null; }

    /** Keeps a face that arrived. The same file sent again only moves to the top. */
    static synchronized void keep(Context c, Draft d) throws IOException {
        long now = System.currentTimeMillis();
        put(d.info, "time", now);
        for (Item i : all(c)) if (new File(i.dir, "face.bin").length() == d.face.length && Arrays.equals(i.face(), d.face)) {
            put(i.info, "time", now); write(new File(i.dir, "info.json"), i.info.toString().getBytes(StandardCharsets.UTF_8)); return;
        }
        File part = new File(dir(c), "part"), done = new File(dir(c), "" + now);
        remove(part); part.mkdirs();
        write(new File(part, "face.bin"), d.face); picture(new File(part, "preview.png"), d.preview);
        for (int k = 0; k < d.pictures.length; k++) picture(new File(part, k + ".png"), d.pictures[k]);
        write(new File(part, "info.json"), d.info.toString().getBytes(StandardCharsets.UTF_8));
        if (!part.renameTo(done)) throw new IOException("could not keep the face");
        List<Item> l = all(c);
        for (int k = l.size() - 1; k >= MOST; k--) { WatchService.log("Oldest sent face removed: " + l.get(k).name()); remove(l.get(k).dir); }
    }
    static void remove(File d) { File[] f = d.listFiles(); if (f != null) for (File x : f) x.delete(); d.delete(); }
    private static void write(File f, byte[] b) throws IOException {
        File t = new File(f.getPath() + ".new");
        try (OutputStream o = new FileOutputStream(t)) { o.write(b); }
        if (!t.renameTo(f)) throw new IOException("could not write " + f.getName());
    }
    private static void picture(File f, Bitmap b) throws IOException { try (OutputStream o = new FileOutputStream(f)) { if (!b.compress(Bitmap.CompressFormat.PNG, 100, o)) throw new IOException("picture"); } }

    /** Only a file that is understood completely may go to the watch. Returns null when it is fine, otherwise the reason. */
    static String problem(byte[] f, int[] screen) {
        if (NativeFace.looksLike(f)) {
            NativeFace n = NativeFace.read(f);
            return n == null ? "The file is damaged." : screen != null && (n.width != screen[0] || n.height != screen[1]) ? "This face is for another screen size." : null;
        }
        return Proto.isPhotoFace(f, screen) ? null : "The file is damaged or for another screen size.";
    }

    // ---- one file with all of them
    static int backup(Context c, OutputStream to) throws IOException {
        try (ZipOutputStream z = new ZipOutputStream(to)) { return entries(c, z); }
    }
    static int entries(Context c, ZipOutputStream z) throws IOException {
        List<Item> l = all(c);
            for (Item i : l) { File[] f = i.dir.listFiles(); if (f != null) for (File x : f) if (allowed(x.getName())) { z.putNextEntry(new ZipEntry(i.dir.getName() + "/" + x.getName())); Files.copy(x.toPath(), z); z.closeEntry(); } }
        return l.size();
    }
    private static boolean allowed(String n) { return n.matches("face\\.bin|preview\\.png|info\\.json|\\d{1,2}\\.png"); }
    /** Adds the faces of a backup that are not here yet. Everything is checked first, because a file can come from anywhere. */
    static synchronized int restore(Context c, InputStream from) throws IOException {
        File in = new File(c.getCacheDir(), "restore");
        File[] old = in.listFiles(); if (old != null) for (File x : old) remove(x);
        in.mkdirs();
        long all = 0; int added = 0;
        try (ZipInputStream z = new ZipInputStream(from)) {
            byte[] b = new byte[32768];
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String[] p = e.getName().split("/");
                if (e.isDirectory() || p.length != 2 || !p[0].matches("\\d{10,16}") || !allowed(p[1])) continue;
                File d = new File(in, p[0]); d.mkdirs();
                try (OutputStream o = new FileOutputStream(new File(d, p[1]))) { long one = 0; for (int n; (n = z.read(b)) > 0; ) { one += n; all += n; if (one > 6_000_000 || all > 400_000_000) throw new IOException("the backup is too big"); o.write(b, 0, n); } }
            }
        }
        File[] f = in.listFiles(File::isDirectory);
        if (f != null) for (File d : f) {
            File to = new File(dir(c), d.getName());
            try {
                Item i = new Item(d);
                if (to.exists() || problem(i.face(), null) != null || BitmapFactory.decodeFile(i.preview().getPath()) == null) { remove(d); continue; }
                to.mkdirs();
                for (File x : Objects.requireNonNull(d.listFiles())) Files.copy(x.toPath(), new File(to, x.getName()).toPath());
                added++;
            } catch (Exception e) { WatchService.log("! Backup: " + d.getName() + ": " + e); remove(to); }
            remove(d);
        }
        return added;
    }
    private History() {}
}
