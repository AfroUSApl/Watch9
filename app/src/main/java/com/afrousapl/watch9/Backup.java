package com.afrousapl.watch9;

import android.content.*;
import android.graphics.BitmapFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** One file for another phone: the settings, the faces in the app and the sent faces. Not in it: health readings, the log and which watch was chosen.
 * Alarms, reminders and medicine are on the watch itself. */
final class Backup {
    private static final Map<String, Integer> NUMBERS = new LinkedHashMap<>();     // name and highest value
    private static final String[] SWITCHES = {"forward", "calls", "reject", "autoupdate"}, LISTS = {"seen", "blocked"}, TEXTS = {"town", "place", "lang"}, CYCLE = {"cycleOn", "cycleBefore", "cyclePeriod", "cycleLength", "cycleHour", "cycleMinute"};
    private static final int[] CYCLE_LEAST = {0, 1, 2, 20, 0, 0}, CYCLE_MOST = {1, 3, 10, 45, 23, 59};
    static { NUMBERS.put("goal", 100_000); NUMBERS.put("clock", 1); NUMBERS.put("units", 1); NUMBERS.put("temp", 1); NUMBERS.put("theme", 2); NUMBERS.put("tone", Ui.TONES.length - 1); }

    static JSONObject settings(Context c, boolean cycle) throws JSONException {
        SharedPreferences p = WatchService.prefs(c);
        JSONObject o = new JSONObject().put("v", 1);
        for (String k : NUMBERS.keySet()) if (p.contains(k)) o.put(k, p.getInt(k, 0));
        for (String k : SWITCHES) if (p.contains(k)) o.put(k, p.getBoolean(k, false));
        for (String k : TEXTS) if (p.contains(k)) o.put(k, p.getString(k, ""));
        for (String k : LISTS) o.put(k, new JSONArray(new TreeSet<>(p.getStringSet(k, Collections.emptySet()))));
        if (cycle && p.contains("cycleDay")) { for (String k : CYCLE) if (p.contains(k)) o.put(k, p.getInt(k, 0)); o.put("cycleDay", p.getLong("cycleDay", 0)); }
        return o;
    }
    /** Takes only what it knows, and only with sensible values. */
    static void apply(Context c, JSONObject o) {
        SharedPreferences.Editor e = WatchService.prefs(c).edit();
        for (Map.Entry<String, Integer> k : NUMBERS.entrySet()) { int v = o.optInt(k.getKey(), -1); if (v >= (k.getKey().equals("goal") ? 500 : 0) && v <= k.getValue()) e.putInt(k.getKey(), v); }
        for (String k : SWITCHES) if (o.has(k)) e.putBoolean(k, o.optBoolean(k));
        for (String k : LISTS) { JSONArray a = o.optJSONArray(k); if (a == null) continue; Set<String> s = new TreeSet<>(); for (int i = 0; i < Math.min(500, a.length()); i++) if (a.optString(i).matches("[\\w.]{1,200}")) s.add(a.optString(i)); e.putStringSet(k, s); }
        if (o.optString("place").matches("-?\\d{1,2}\\.\\d{2},-?\\d{1,3}\\.\\d{2}") && !o.optString("town").isEmpty())
            e.putString("place", o.optString("place")).putString("town", Proto.cut(o.optString("town"), 200)).remove("weather").remove("weatherAt");
        if (o.has("lang") && Arrays.asList(L.CODES).contains(o.optString("lang"))) e.putString("lang", o.optString("lang"));
        long day = o.optLong("cycleDay", -1);
        if (day > 10_000 && day < 60_000) {
            e.putLong("cycleDay", day);
            for (int i = 0; i < CYCLE.length; i++) { int v = o.optInt(CYCLE[i], -1); if (v >= CYCLE_LEAST[i] && v <= CYCLE_MOST[i]) e.putInt(CYCLE[i], v); }
        }
        e.apply();
    }

    private static final String FACE = "[\\p{L}\\p{N}][\\p{L}\\p{N} ._-]{0,60}?\\.(png|thumb|bcs|src|\\d{1,2}\\.frame)";
    static String write(Context c, OutputStream to, boolean cycle) throws Exception {
        int faces = 0, sent;
        try (ZipOutputStream z = new ZipOutputStream(to)) {
            z.putNextEntry(new ZipEntry("settings.json")); z.write(settings(c, cycle).toString(1).getBytes(StandardCharsets.UTF_8)); z.closeEntry();
            File[] f = Faces.dir(c).listFiles();
            if (f != null) for (File x : f) if (x.getName().matches(FACE)) { if (x.getName().endsWith(".png")) faces++; z.putNextEntry(new ZipEntry("library/" + x.getName())); Files.copy(x.toPath(), z); z.closeEntry(); }
            sent = History.entries(c, z);
        }
        return "Saved: settings, " + count(faces, "face") + ", " + count(sent, "sent face");
    }
    private static String count(int n, String s) { return n + " " + s + (n == 1 ? "" : "s"); }

    interface Open { InputStream open() throws IOException; }
    static String read(Context c, Open from, boolean withSettings) throws Exception {
        File in = new File(c.getCacheDir(), "library"); History.remove(in); in.mkdirs();
        JSONObject o = null; long all = 0;
        try (ZipInputStream z = new ZipInputStream(from.open())) {
            byte[] b = new byte[32768];
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                boolean set = e.getName().equals("settings.json");
                if (!set && !(e.getName().startsWith("library/") && e.getName().substring(8).matches(FACE))) continue;
                File to = new File(in, set ? "settings.json" : e.getName().substring(8));
                long one = 0;
                try (OutputStream q = new FileOutputStream(to)) { for (int n; (n = z.read(b)) > 0; ) { one += n; all += n; if (one > (set ? 500_000 : 6_000_000) || all > 400_000_000) throw new IOException("the backup is too big"); q.write(b, 0, n); } }
                if (set) o = new JSONObject(new String(Files.readAllBytes(to.toPath()), StandardCharsets.UTF_8));
            }
        }
        int faces = 0;
        File[] f = in.listFiles((d, n) -> n.endsWith(".png"));
        if (f != null) for (File x : f) {
            File to = new File(Faces.dir(c), x.getName());
            if (to.exists() || !picture(x)) continue;
            boolean good = true;
            for (int i = 1; Faces.frame(x, i).exists(); i++) good &= picture(Faces.frame(x, i));
            File own = Faces.original(x);
            if (!good || own.exists() && NativeFace.read(Files.readAllBytes(own.toPath())) == null) { WatchService.log("! Backup: " + x.getName() + " is damaged and was left out"); continue; }
            String base = Faces.name(x) + ".";
            for (File y : Objects.requireNonNull(in.listFiles((d, n) -> n.startsWith(base) && n.substring(base.length()).matches("thumb|bcs|src|\\d{1,2}\\.frame")))) Files.copy(y.toPath(), new File(to.getParentFile(), y.getName()).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            Files.copy(x.toPath(), to.toPath());
            to.setLastModified(System.currentTimeMillis() - faces * 1000L); faces++;
        }
        History.remove(in);
        int sent; try (InputStream s = from.open()) { sent = History.restore(c, s); }
        if (o == null && faces + sent == 0) return "Nothing new in this file";
        if (o != null && withSettings) apply(c, o);
        return "Restored: " + (o != null && withSettings ? "settings, " : "") + count(faces, "face") + ", " + count(sent, "sent face");
    }
    private static boolean picture(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(f.getPath(), o);
        return o.outWidth > 0 && o.outHeight > 0 && o.outWidth <= 2000 && o.outHeight <= 2000;
    }
    private Backup() {}
}
