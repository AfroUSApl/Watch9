package com.afrousapl.watch9;

import android.content.Context;
import java.time.LocalDate;
import java.util.*;

/** Made-up data for the screenshots that GitHub takes. Used only in debug builds. */
final class Demo {
    static void fill(Context c) {
        Random r = new Random(9);
        LocalDate t = LocalDate.now();
        for (int d = 0; d < 7; d++) {
            int[] s = new int[24], h = new int[48], o = new int[48];
            for (int i = 7; i < 22; i++) s[i] = r.nextInt(5) == 0 ? 0 : 60 + r.nextInt(i == 8 || i == 15 ? 1900 : 650);
            for (int i = 0; i < 48; i++) { h[i] = (i < 14 ? 58 : 74) + r.nextInt(i < 14 ? 8 : 34); if (i % 3 == 0) o[i] = 95 + r.nextInt(5); }
            Health.put(c, Health.STEPS, t.minusDays(d), s); Health.put(c, Health.HR, t.minusDays(d), h); Health.put(c, Health.OX, t.minusDays(d), o);
            int a = 1798000000 / 86400 * 86400 + 21 * 3600 + 1800;
            int[] z = {a, a + 520 * 60, 1, 60, 2, 70 + r.nextInt(30), 1, 85, 0, 8, 1, 60, 2, 50, 1, 95, 2, 30, 1, 40};
            Health.put(c, Health.SLEEP, t.minusDays(d), z);
        }
        WatchService.steps = 6240; WatchService.metres = 4310; WatchService.kcal = 212; WatchService.heart = 78; WatchService.oxygen = 98;
        WatchService.info.put("Battery", "73%"); WatchService.info.put("Firmware", "NJY-N4Q-1.1.7"); WatchService.info.put("Hardware code", "0102030405060708");
        WatchService.features.put("Screen", "240 × 294"); WatchService.features.put("Heart rate", "Yes"); WatchService.features.put("Video watch face", "Yes"); WatchService.features.put("Face without clock", "Yes");
        WatchService.alarms = new int[][]{{1, 3, 0x3E, 7, 30}, {0, 1, 0, 9, 0}, new int[5], new int[5]};
        WatchService.medicine = new int[]{1, 127, 8, 0, 20, 0, 0, 0};
        WatchService.prefs(c).edit().putInt("cycleOn", 1).putInt("cycleBefore", 2).putLong("cycleDay", t.toEpochDay() - 12).apply();
        WatchService.sit = new int[]{1, 60, 9, 0, 18, 0}; WatchService.drink = new int[]{0, 90, 9, 0, 20, 0}; WatchService.wrist = new int[]{1, 0, 0, 0, 23, 59};
        for (java.io.File f : Faces.all(c)) Faces.delete(f);
        try { Faces.add(c, "Night sky.bin", face(0x0B1540, 0x5A2A82)); Faces.add(c, "Sunrise.bin", face(0xE8743B, 0xF6D365), "demo 1"); Faces.add(c, "Meadow.bin", moving(face(0x0E5A4A, 0x9BD770)), "demo 2"); } catch (Exception e) { throw new RuntimeException(e); }
        WatchService.screen = new int[]{240, 294, 160, 189};
        WatchService.status = "Connected"; WatchService.ready = true;
        WatchService.prefs(c).edit().putString("town", "Ealing, Greater London, United Kingdom").putLong("weatherAt", System.currentTimeMillis())
                .putString("weather", "{\"current\":{\"temperature_2m\":8.2,\"weather_code\":61},\"daily\":{\"temperature_2m_min\":[4],\"temperature_2m_max\":[10]}}").apply();
    }
    /** Saves all sent faces to a file, deletes them, brings them back and compares. */
    static void backup(Context c) {
        try {
            List<History.Item> a = History.all(c);
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            History.backup(c, o);
            List<byte[]> f = new ArrayList<>(); for (History.Item i : a) f.add(i.face());
            int again = History.restore(c, new java.io.ByteArrayInputStream(o.toByteArray()));
            for (History.Item i : a) History.remove(i.dir);
            int back = History.restore(c, new java.io.ByteArrayInputStream(o.toByteArray()));
            List<History.Item> b = History.all(c);
            boolean same = b.size() == a.size(); for (int i = 0; same && i < a.size(); i++) same = Arrays.equals(f.get(i), b.get(i).face()) && b.get(i).info.toString().equals(a.get(i).info.toString()) && b.get(i).pictures() > 0;
            WatchService.log("Backup test: " + a.size() + " faces, " + o.size() + " bytes, added while there " + again + ", restored " + back + ", same " + same);
            android.content.SharedPreferences p = WatchService.prefs(c);
            p.edit().putInt("goal", 9100).putInt("tone", 2).putString("place", "51.51,-0.31").putString("town", "Ealing").apply();
            java.io.ByteArrayOutputStream z = new java.io.ByteArrayOutputStream(), y = new java.io.ByteArrayOutputStream();
            String said = Backup.write(c, z, false); Backup.write(c, y, true);
            boolean hidden = !Backup.settings(c, false).toString().contains("cycle"), shown = Backup.settings(c, true).has("cycleDay");
            long day = p.getLong("cycleDay", 0);
            Map<String, Long> had = new TreeMap<>(); for (java.io.File x : Faces.dir(c).listFiles()) had.put(x.getName(), x.length());
            for (java.io.File x : Faces.all(c)) Faces.delete(x);
            p.edit().putInt("goal", 500).putInt("tone", 5).remove("cycleDay").remove("town").remove("place").apply();
            String only = Backup.read(c, () -> new java.io.ByteArrayInputStream(z.toByteArray()), false); boolean kept = p.getInt("goal", 0) == 500;
            Map<String, Long> has = new TreeMap<>(); for (java.io.File x : Faces.dir(c).listFiles()) has.put(x.getName(), x.length());
            String full = Backup.read(c, () -> new java.io.ByteArrayInputStream(z.toByteArray()), true); boolean set = p.getInt("goal", 0) == 9100 && p.getInt("tone", 0) == 2 && "Ealing".equals(p.getString("town", "")) && !p.contains("cycleDay");
            Backup.read(c, () -> new java.io.ByteArrayInputStream(y.toByteArray()), true);
            WatchService.log("Full backup test: " + said + " | " + only + " | " + full + " | period left out " + hidden + ", asked for " + shown + " " + (p.getLong("cycleDay", 0) == day) + ", faces same " + had.equals(has) + ", settings kept " + kept + ", settings back " + set);
            p.edit().remove("tone").remove("goal").apply();
        } catch (Exception e) { WatchService.log("! Backup test: " + e); }
    }
    /** A small made-up face in the same layout as a real file: a background of 200 colours and one row of digits. */
    static byte[] face(int from, int to) {
        int w = 240, h = 280, at = 44, dw = 30, dh = 400;
        byte[] b = new byte[at + 400 + w * h + 4 + dw * dh];
        b[0] = 2;
        int[][] rec = {{9, 0, 0, w, h, at, at + 400}, {0, 105, 60, dw, dh, at + 400 + w * h, at + 404 + w * h}};
        for (int i = 0; i < 2; i++) { int o = 4 + 20 * i; b[o] = (byte) rec[i][0]; for (int k = 0; k < 4; k++) put(b, o + 4 + 2 * k, rec[i][k + 1], 2); put(b, o + 12, rec[i][5], 4); put(b, o + 16, rec[i][6], 4); }
        b[25] = (byte) 138; b[26] = (byte) 130;
        for (int i = 0; i < 200; i++) {
            int r = mix(from >> 16, to >> 16, i), g = mix(from >> 8, to >> 8, i), l = mix(from, to, i);
            put(b, at + 2 * i, r >> 3 << 11 | g >> 2 << 5 | l >> 3, 2);
        }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) b[at + 400 + y * w + x] = (byte) Math.max(0, Math.min(199, y * 200 / h + (int) (12 * Math.sin(x / 24.0))));
        put(b, at + 402 + w * h, 0xFFFF, 2);
        for (int d = 0; d < 10; d++) for (int y = 4; y < 36; y++) for (int x = 6; x < 24; x++) if (x < 11 || x > 18 || y < 9 || y > 30) b[at + 404 + w * h + (d * 40 + y) * dw + x] = 1;
        return b;
    }
    /** Turns the made-up face into a moving one: its background read as two stacked pictures. */
    static byte[] moving(byte[] b) { b[4] = (byte) 0xFD; b[5] = (byte) 0x82; return b; }
    private static int mix(int a, int b, int i) { return ((a & 255) * (199 - i) + (b & 255) * i) / 199; }
    private static void put(byte[] b, int o, int v, int n) { for (int i = 0; i < n; i++) b[o + i] = (byte) (v >> 8 * i); }
    private Demo() {}
}
