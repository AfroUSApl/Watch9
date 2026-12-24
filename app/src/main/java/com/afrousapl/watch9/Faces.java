package com.afrousapl.watch9;

import android.content.Context;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;

/** Faces kept in the app. Each is a picture (name.png) with an optional nicer thumbnail (name.thumb). */
final class Faces {
    static File dir(Context c) { File d = new File(c.getFilesDir(), "faces"); d.mkdirs(); return d; }
    static List<File> all(Context c) {
        File[] a = dir(c).listFiles((d, n) -> n.endsWith(".png"));
        List<File> l = new ArrayList<>(a == null ? Collections.emptyList() : Arrays.asList(a));
        l.sort((x, y) -> Long.compare(y.lastModified(), x.lastModified()));
        return l;
    }
    static String name(File f) { String n = f.getName(); return n.substring(0, n.length() - 4); }
    static File thumb(File f) { return new File(f.getParentFile(), name(f) + ".thumb"); }
    /** Other pictures of a moving face, saved next to the first one. */
    static File frame(File f, int n) { return n == 0 ? f : new File(f.getParentFile(), name(f) + "." + n + ".frame"); }
    /** The untouched file of a complete face made for this watch, if this is one. */
    static File original(File f) { return new File(f.getParentFile(), name(f) + ".bcs"); }
    /** Which file on GitHub this face came from. */
    private static File source(File f) { return new File(f.getParentFile(), name(f) + ".src"); }
    /** Which file on GitHub each face came from, by its fingerprint. */
    static Map<String, File> sources(Context c) {
        Map<String, File> m = new HashMap<>();
        for (File f : downloaded(c)) try { m.put(new String(java.nio.file.Files.readAllBytes(source(f).toPath())), f); } catch (IOException ignored) {}
        return m;
    }
    /** Every face that came from GitHub, also one that was downloaded twice. */
    static List<File> downloaded(Context c) { List<File> l = all(c); l.removeIf(f -> !source(f).exists()); return l; }
    /** All files of one face together. */
    static long size(File f) { long n = f.length() + thumb(f).length() + original(f).length() + source(f).length(); for (int i = frames(f) - 1; i > 0; i--) n += frame(f, i).length(); return n; }
    private static void mark(File f, String from) throws IOException { if (from != null) try (OutputStream o = new FileOutputStream(source(f))) { o.write(from.getBytes()); } }
    static int frames(File f) { int n = 1; while (frame(f, n).exists()) n++; return n; }
    static void delete(File f) { for (int i = frames(f) - 1; i > 0; i--) frame(f, i).delete(); thumb(f).delete(); original(f).delete(); source(f).delete(); f.delete(); }

    static File save(Context c, String name, Bitmap picture, Bitmap thumb) throws IOException {
        String n = name.replaceAll("(?i)\\.bin$", "").replaceAll("[^\\p{L}\\p{N} ._-]", "_").trim();
        if (n.isEmpty() || n.startsWith(".")) n = "Face";
        if (n.length() > 40) n = n.substring(0, 40);
        File f = new File(dir(c), n + ".png");
        for (int i = 2; f.exists(); i++) f = new File(dir(c), n + " " + i + ".png");
        if (thumb != null) write(thumb, thumb(f));
        write(picture, f);
        return f;
    }
    /** Keeps a moving face: every picture, the first one as the face itself. */
    static File save(Context c, String name, Bitmap[] pictures) throws IOException {
        File f = save(c, name, pictures[0], null);
        for (int i = 1; i < pictures.length; i++) write(pictures[i], frame(f, i));
        return f;
    }
    /** Adds the moving faces that come with the app, unless they are already there. Returns how many were added. */
    static int addReadyMade(Context c) throws IOException {
        int added = 0;
        String[] l = c.getAssets().list("faces");
        for (String n : l == null ? new String[0] : l) {
            if (!n.endsWith(".0.jpg")) continue;
            String name = n.substring(0, n.length() - 6);
            if (new File(dir(c), name + ".png").exists()) continue;
            List<String> files = Arrays.asList(l);
            int n1 = 0; while (files.contains(name + "." + n1 + ".jpg")) n1++;
            Bitmap[] p = new Bitmap[n1];
            for (int i = 0; i < p.length; i++) try (InputStream in = c.getAssets().open("faces/" + name + "." + i + ".jpg")) { p[i] = BitmapFactory.decodeStream(in); }
            save(c, name, p); added++;
        }
        return added;
    }
    private static void write(Bitmap b, File f) throws IOException { try (OutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } }

    /** Adds a .bin file. Returns null when it worked, otherwise what to tell the user. */
    static String add(Context c, Uri u) {
        String name = "Face";
        try (Cursor q = c.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) { if (q != null && q.moveToFirst() && q.getString(0) != null) name = q.getString(0); } catch (Exception ignored) {}
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[32768];
            for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > 5_000_000) return name + ": the file is too big for a watch face."; }
            return add(c, name, o.toByteArray());
        } catch (Exception e) { WatchService.log("! Could not read " + name + ": " + e); return name + ": could not be read."; }
    }
    static String add(Context c, String name, byte[] data) throws IOException { return add(c, name, data, null); }
    /** @param from fingerprint of the file on GitHub, or null */
    static String add(Context c, String name, byte[] data, String from) throws IOException {
        if (NativeFace.looksLike(data)) {
            NativeFace n = NativeFace.read(data);
            if (n == null) { WatchService.log("! Watch's own face not understood: " + name + ", " + data.length + " bytes, reason: " + NativeFace.why); return name + ": this face is damaged or of a newer kind, so it was not added."; }
            Bitmap[] p = new Bitmap[n.frames.length];
            for (int i = 0; i < p.length; i++) p[i] = Bitmap.createBitmap(n.frames[i], n.width, n.height, Bitmap.Config.ARGB_8888);
            File saved = save(c, name, p);
            try (OutputStream o = new FileOutputStream(original(saved))) { o.write(data); } catch (IOException e) { delete(saved); throw e; }
            mark(saved, from);
            WatchService.log("Watch's own face added: " + name + ", " + n.width + " x " + n.height + ", pictures: " + p.length);
            return null;
        }
        FaceFile f = FaceFile.read(data);
        if (f == null) {
            WatchService.log("! Face file not recognised: " + name + ", " + data.length + " bytes, reason: " + FaceFile.why + ", starts " + Proto.hex(Arrays.copyOf(data, Math.min(48, data.length))));
            return name + ": this kind of face file is not supported, so it was not added.";
        }
        File saved = save(c, name, bitmap(f, f.frames[0]), bitmap(f, f.preview));
        for (int i = 1; i < f.frames.length; i++) write(bitmap(f, f.frames[i]), frame(saved, i));
        mark(saved, from);
        WatchService.log("Face added: " + name + ", " + f.width + " x " + f.height + ", pictures: " + f.frames.length);
        return null;
    }
    private static Bitmap bitmap(FaceFile f, int[] p) { return Bitmap.createBitmap(p, f.width, f.height, Bitmap.Config.ARGB_8888); }
    private Faces() {}
}
