package com.afrousapl.watch9;

import android.content.Context;
import java.io.File;
import java.util.*;

/** What Watch9 keeps on the phone, all of it in the app's own folder: faces (files/faces), sent faces (files/sent) and copies of GitHub previews (cache/online).
 * Photos taken with the watch and files saved by hand are outside of that folder and are never touched here. */
final class Storage {
    private static final String[] TEMPORARY = {"online", "library", "restore"};
    int downloads, others, sent;
    long downloadBytes, otherBytes, sentBytes, temporaryBytes, logBytes, restBytes, free;

    /** Reads many files, so not on the main thread. */
    static Storage read(Context c) {
        Storage s = new Storage();
        Collection<File> d = Faces.downloaded(c);
        for (File f : Faces.all(c)) if (d.contains(f)) { s.downloads++; s.downloadBytes += Faces.size(f); } else { s.others++; s.otherBytes += Faces.size(f); }
        s.sent = History.all(c).size(); s.sentBytes = size(History.dir(c));
        for (String t : TEMPORARY) s.temporaryBytes += size(new File(c.getCacheDir(), t));
        File[] a = c.getFilesDir().listFiles();
        if (a != null) for (File f : a) if (f.getName().equals("log.txt")) s.logBytes = f.length(); else if (!f.equals(Faces.dir(c)) && !f.equals(History.dir(c))) s.restBytes += size(f);
        s.restBytes += size(new File(c.getDataDir(), "shared_prefs"));
        s.free = c.getFilesDir().getUsableSpace();
        return s;
    }
    long all() { return downloadBytes + otherBytes + sentBytes + temporaryBytes + logBytes + restBytes; }
    static String text(long bytes) { return bytes >= 1_000_000_000 ? String.format(L.numbers(), "%.1f GB", bytes / 1e9) : bytes >= 1_000_000 ? String.format(L.numbers(), "%.1f MB", bytes / 1e6) : (bytes + 999) / 1000 + " KB"; }

    static void deleteDownloads(Context c) { for (File f : Faces.downloaded(c)) Faces.delete(f); }
    static void deleteFaces(Context c) { for (File f : Faces.all(c)) Faces.delete(f); }
    static void deleteSent(Context c) { for (History.Item i : History.all(c)) History.remove(i.dir); }
    static void deleteTemporary(Context c) { for (String t : TEMPORARY) delete(new File(c.getCacheDir(), t)); }

    private static long size(File f) {
        File[] a = f.listFiles();
        if (a == null) return f.length();
        long n = 0; for (File x : a) n += size(x); return n;
    }
    private static void delete(File f) { File[] a = f.listFiles(); if (a != null) for (File x : a) delete(x); f.delete(); }
    private Storage() {}
}
