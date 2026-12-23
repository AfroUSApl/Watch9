package com.afrousapl.watch9;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Log kept in memory and in a file, so it survives restarts and crashes. Used from any thread. */
final class AppLog {
    private static final int MAX_LINES = 4000;
    private static final long MAX_BYTES = 600_000;
    private static final ArrayDeque<String> lines = new ArrayDeque<>();
    private static File file;
    private static Writer out;

    static synchronized void init(Context c) {
        file = new File(c.getFilesDir(), "log.txt");
        try { if (file.exists()) for (String l : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) keep(l); } catch (Exception ignored) {}
        if (file.length() > MAX_BYTES) rewrite(); else open();
    }
    static synchronized void add(String s) {
        String t = new SimpleDateFormat("dd/MM HH:mm:ss", Locale.UK).format(new Date()) + "  ";
        for (String l : s.split("\n")) {
            keep(t + l);
            try { if (out != null) { out.write(t + l + "\n"); out.flush(); } } catch (IOException ignored) {}
        }
        if (file != null && file.length() > MAX_BYTES) rewrite();
    }
    static void crash(String trace) { add("! APP CRASH\n" + trace.replaceAll("(?m)^", "! ")); }
    static synchronized List<String> all() { return new ArrayList<>(lines); }
    static synchronized void clear() { lines.clear(); rewrite(); }

    private static void keep(String l) { lines.add(l); if (lines.size() > MAX_LINES) lines.poll(); }
    private static void open() { try { out = new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8); } catch (IOException e) { out = null; } }
    private static void rewrite() {
        while (lines.size() > MAX_LINES / 2) lines.poll();
        try { if (out != null) out.close(); Files.write(file.toPath(), lines, StandardCharsets.UTF_8); } catch (Exception ignored) {}
        open();
    }
    private AppLog() {}
}
