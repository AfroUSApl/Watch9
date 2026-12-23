package com.afrousapl.watch9;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** NJY / RuiYu frames: BC, command, control (1 read, 2 write, 3 reply), length, payload, checksum. No Android code here. */
final class Proto {
    static final int FIND = 0, NOTIFY = 11, PRODUCT = 60, FIRMWARE = 62, UI = 63, TIME = 67, BATTERY = 72, STEPS_DAY = 74,
            SLEEP = 79, HR_LIVE = 92, HR_DAY = 95, OX_DAY = 96, CAMERA = 100, PHONE_TYPE = 103, TODAY = 105, FIND_PHONE = 106, CALL = 111, FEATURES = 121,
            UNITS = 66, CLOCK = 68, TEMP_UNIT = 69, GOAL = 73, WEATHER_WEEK = 82, WEATHER_NOW = 83, WRIST = 84, SIT = 86, DRINK = 87, ALARMS = 90, ALL_DAY = 98, CONFIG = 102, CALL_MAC = 122, WOMEN = 110, MEDICINE = 123,
            FACE_START = 200, FACE_DATA = 201, FACE_END = 202, FACE_CHUNK = 230;
    static final int T_OTHER = 0, T_CALL = 1, T_SMS = 3, T_WECHAT = 4, T_FACEBOOK = 6, T_MESSENGER = 7, T_TWITTER = 8, T_WHATSAPP = 11, T_KAKAO = 13;
    static final int[] FEATURE_BYTE = {16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 9, 10, 14, 15};
    static final String[] FEATURE_NAME = {"Custom watch face", "Watch face library", "Bluetooth calls", "Find phone", "Find watch", "Heart rate",
            "Blood pressure", "Blood oxygen", "ECG", "Temperature", "Alarms", "Schedule", "Sit reminder", "Drink reminder", "Wash hands reminder",
            "Weather", "Women's health", "Medicine reminder", "QR codes", "GPS workouts", "Map", "Lyrics", "Video watch face", "Face without clock"};

    static byte[] frame(int cmd, int control, byte... p) {
        byte[] f = new byte[p.length + 5];
        f[0] = (byte) 0xBC; f[1] = (byte) cmd; f[2] = (byte) control; f[3] = (byte) p.length;
        int sum = 0;
        for (int i = 0; i < p.length; i++) { f[4 + i] = p[i]; sum += p[i]; }
        f[f.length - 1] = (byte) sum;
        return f;
    }
    static byte[] read(int cmd) { return frame(cmd, 1, (byte) 0); }
    static byte[] write(int cmd, int... p) {
        byte[] b = new byte[p.length];
        for (int i = 0; i < p.length; i++) b[i] = (byte) p[i];
        return frame(cmd, 2, b);
    }
    /** The watch wants local time: Unix seconds plus the UTC offset, little-endian. */
    static byte[] time(long utcMillis, int offsetMillis) {
        long s = (utcMillis + offsetMillis) / 1000;
        return write(TIME, (int) s & 255, (int) (s >> 8) & 255, (int) (s >> 16) & 255, (int) (s >> 24) & 255);
    }
    static byte[] notification(int type, String title, String text) {
        byte[] t = (cut(title.trim(), 60) + ": ").getBytes(StandardCharsets.UTF_8);
        String c = cut(text.trim(), 100);
        byte[] b = (c.isEmpty() ? " " : c).getBytes(StandardCharsets.UTF_8);
        byte[] p = new byte[3 + t.length + b.length];
        p[0] = (byte) type; p[1] = (byte) (t.length - 2); p[2] = (byte) b.length;
        System.arraycopy(t, 0, p, 3, t.length);
        System.arraycopy(b, 0, p, 3 + t.length, b.length);
        return frame(NOTIFY, 2, p);
    }
    /** Photo face: 16-byte header, the screen picture, the preview picture, one zero. Pixels are RGB565, high byte first. Place: 0 top right, 1 bottom left, 2 no clock (only if the watch says it can). */
    static byte[] photoFace(int place, int rgb, int w, int h, int sw, int sh, int[] big, int[] small) { return photoFace(place, rgb, w, h, sw, sh, new int[][]{big}, small); }
    /** Several pictures make a moving face: their number goes in byte 6, and they follow each other before the preview. The original app sends 5. */
    static final int MAX_MOVING = 5;
    static byte[] photoFace(int place, int rgb, int w, int h, int sw, int sh, int[][] big, int[] small) {
        if (big.length < 1 || big.length > MAX_MOVING || small.length != sw * sh) throw new IllegalArgumentException("pictures");
        for (int[] b : big) if (b.length != w * h) throw new IllegalArgumentException("picture size");
        byte[] f = new byte[17 + 2 * (big.length * w * h + small.length)];
        int[] head = {place, 0, 0, rgb >> 16, rgb >> 8, rgb, big.length > 1 ? big.length : 0, 0, h, h >> 8, w, w >> 8, sh, sh >> 8, sw, sw >> 8};
        int o = 0;
        for (int x : head) f[o++] = (byte) x;
        for (int k = 0; k <= big.length; k++) for (int c : k < big.length ? big[k] : small) {
            int v = (c >> 8 & 0xF800) | (c >> 5 & 0x07E0) | (c >> 3 & 0x001F);
            f[o++] = (byte) (v >> 8); f[o++] = (byte) v;
        }
        return f;
    }
    /** Checks a photo face made by photoFace. screen: {width, height, preview width, preview height}, or null for any. */
    static boolean isPhotoFace(byte[] f, int[] screen) {
        if (f.length < 17 || u8(f, 0) > 2 || u8(f, 6) > MAX_MOVING) return false;
        int h = u16(f, 8), w = u16(f, 10), sh = u16(f, 12), sw = u16(f, 14);
        if (w < 100 || h < 100 || w > 600 || h > 600 || sw < 1 || sh < 1 || sw > w || sh > h || screen != null && (w != screen[0] || h != screen[1] || sw != screen[2] || sh != screen[3])) return false;
        return f.length == 17 + 2 * (Math.max(1, u8(f, 6)) * w * h + sw * sh);
    }
    static int facePackets(byte[] f) { return (f.length + FACE_CHUNK - 1) / FACE_CHUNK; }
    static byte[] faceStart(byte[] f) {
        int n = f.length, k = facePackets(f);
        return write(FACE_START, 1, n & 255, n >> 8 & 255, n >> 16 & 255, n >> 24 & 255, k & 255, k >> 8 & 255);
    }
    static byte[] facePacket(byte[] f, int i) {
        int from = i * FACE_CHUNK, n = Math.min(FACE_CHUNK, f.length - from);
        byte[] p = new byte[n + 2];
        p[0] = (byte) i; p[1] = (byte) (i >> 8);
        System.arraycopy(f, from, p, 2, n);
        return frame(FACE_DATA, 2, p);
    }
    static byte[] readAlarms() { return frame(ALARMS, 1, (byte) -1); }
    /** Four alarms of {on, type, days, hour, minute}. Type 0 = empty, 1 = once, 3 = weekly. Days: bit 0 = Sunday to bit 6 = Saturday. */
    static byte[] alarms(int[][] a) {
        int[] p = new int[21];
        p[0] = 255;
        for (int i = 0; i < 4; i++) for (int k = 0; k < 5; k++) p[1 + i * 5 + k] = a[i][k];
        return write(ALARMS, p);
    }
    static int[][] parseAlarms(byte[] p) {
        if (p.length < 21) return null;
        int[][] a = new int[4][5];
        for (int i = 0; i < 4; i++) {
            for (int k = 0; k < 5; k++) a[i][k] = u8(p, 1 + i * 5 + k);
            if (a[i][3] > 23 || a[i][4] > 59) a[i] = new int[5];
        }
        return a;
    }
    /** {on, days (bit 0 = Sunday), then three times of hour and minute}. A time that is not used is 0, 0. */
    /** The watch checks all three times, so an unused one left at 00:00 would ring at midnight. It gets a copy of a used one, which rings only once. Returns true if something changed. */
    static boolean fillMedicine(int[] m) {
        int used = 0;
        for (int i = 6; i >= 2; i -= 2) if (m[i] + m[i + 1] > 0) used = i;
        if (used == 0) return false;
        boolean changed = false;
        for (int i = 2; i < 8; i += 2) if (m[i] + m[i + 1] == 0) { m[i] = m[used]; m[i + 1] = m[used + 1]; changed = true; }
        return changed;
    }
    static byte[] medicine(int[] m) { if (m.length != 8) throw new IllegalArgumentException("medicine"); return write(MEDICINE, m); }
    /** {on, days before, days of period, days of cycle, hour, minute} and the first day of the last period, as days since 1970. */
    static byte[] women(int[] w, long firstDay) {
        long a = firstDay * 86400, t = w[4] * 3600L + w[5] * 60L;
        int[] p = {1, 1, w[1], w[0], w[2], w[3], 0, 0, 0, 0, 0, 0, 0, 0};
        for (int i = 0; i < 4; i++) { p[6 + i] = (int) (a >> 8 * i) & 255; p[10 + i] = (int) (t >> 8 * i) & 255; }
        return write(WOMEN, p);
    }
    /** The next expected first day on or after today: a plain count of cycles, not a medical prediction. */
    static long nextPeriod(long firstDay, int cycle, long today) { return today <= firstDay ? firstDay : firstDay + (today - firstDay + cycle - 1) / cycle * cycle; }
    static byte[] goal(int steps) { return write(GOAL, steps & 255, steps >> 8 & 255, steps >> 16 & 255, steps >> 24 & 255); }
    /** Days of {weekday 0 = Sunday, type, high, low, pressure, UV, humidity, wind direction, wind force, visibility in m, rain in mm}. */
    static byte[] forecast(int[][] days) {
        int[] p = new int[days.length * 16];
        for (int i = 0; i < days.length; i++) {
            int[] d = days[i];
            int o = i * 16;
            p[o] = d[0]; p[o + 1] = d[1]; p[o + 2] = d[2]; p[o + 3] = d[3];
            p[o + 4] = d[4] & 255; p[o + 5] = d[4] >> 8 & 255;
            p[o + 6] = d[5]; p[o + 7] = d[6]; p[o + 8] = d[7]; p[o + 9] = d[8];
            p[o + 10] = d[9] & 255; p[o + 11] = d[9] >> 8 & 255;
            p[o + 12] = d[10] & 255; p[o + 13] = d[10] >> 8 & 255;
        }
        return write(WEATHER_WEEK, p);
    }
    /** Degrees to 1 = east, 2 = south-east … 8 = north-east. */
    static int windDirection(int deg) { int s = Math.round((((deg % 360) + 360) % 360) / 45f) % 8; return s >= 2 ? s - 1 : s + 7; }
    static int beaufort(int kmh) { int[] t = {1, 6, 12, 20, 29, 39, 50, 62, 75, 89, 103, 118}; int b = 0; while (b < t.length && kmh >= t[b]) b++; return b; }
    /** {local start, local end, stage, minutes, …} in seconds as the watch stores them, or null. */
    static int[] sleep(byte[] p) {
        if (p.length < 22) return null;
        long a = u32(p, 12), b = u32(p, 16);
        if (a == 0 || b <= a || b - a > 24 * 3600) return null;
        List<Integer> l = new ArrayList<>();
        l.add((int) a); l.add((int) b);
        int sum = 0, max = (int) (b - a) / 60 + 2;
        for (int i = 20; i + 1 < p.length && sum < max; i += 2) {
            int m = u8(p, i + 1);
            if (m == 0) continue;
            l.add(u8(p, i)); l.add(m); sum += m;
        }
        if (sum == 0) return null;
        int[] r = new int[l.size()];
        for (int i = 0; i < r.length; i++) r[i] = l.get(i);
        return r;
    }
    /** Cuts to a number of UTF-8 bytes without splitting a character. */
    static String cut(String s, int max) {
        int n = 0, i = 0;
        while (i < s.length()) {
            int cp = s.codePointAt(i), w = cp < 0x80 ? 1 : cp < 0x800 ? 2 : cp < 0x10000 ? 3 : 4;
            if (n + w > max) break;
            n += w; i += Character.charCount(cp);
        }
        return s.substring(0, i);
    }
    static int typeFor(String pkg) {
        switch (pkg) {
            case "com.whatsapp": case "com.whatsapp.w4b": return T_WHATSAPP;
            case "com.facebook.orca": case "com.facebook.mlite": return T_MESSENGER;
            case "com.facebook.katana": case "com.facebook.lite": return T_FACEBOOK;
            case "com.twitter.android": return T_TWITTER;
            case "com.tencent.mm": return T_WECHAT;
            case "com.kakao.talk": return T_KAKAO;
            case "com.google.android.apps.messaging": case "com.samsung.android.messaging": case "com.android.mms": case "com.android.messaging":
            case "org.lineageos.messaging": return T_SMS;
            default: return T_OTHER;
        }
    }
    static int u8(byte[] p, int i) { return p[i] & 255; }
    static int u16(byte[] p, int i) { return u8(p, i) | u8(p, i + 1) << 8; }
    static long u32(byte[] p, int i) { return (u16(p, i) | (long) u16(p, i + 2) << 16) & 0xFFFFFFFFL; }
    static String text(byte[] p) { return new String(p, StandardCharsets.UTF_8).replace("\0", "").trim(); }
    static String hex(byte[] a) {
        StringBuilder s = new StringBuilder();
        for (byte b : a) s.append(String.format("%02X ", b & 255));
        return s.toString().trim();
    }

    static final class Frame {
        final int cmd; final byte[] data;
        Frame(int c, byte[] d) { cmd = c; data = d; }
    }
    /** Joins Bluetooth packets back into whole frames; skips bytes that do not form a valid one. */
    static final class Reader {
        private byte[] buf = new byte[0];
        void reset() { buf = new byte[0]; }
        boolean pending() { return buf.length > 0; }
        List<Frame> add(byte[] in) {
            byte[] all = new byte[buf.length + in.length];
            System.arraycopy(buf, 0, all, 0, buf.length);
            System.arraycopy(in, 0, all, buf.length, in.length);
            List<Frame> out = new ArrayList<>();
            int i = 0;
            while (i < all.length) {
                if (all[i] != (byte) 0xBC) { i++; continue; }
                if (all.length - i < 4) break;
                int len = all[i + 3] & 255;
                if (all.length - i < len + 5) break;
                byte sum = 0;
                for (int k = 0; k < len; k++) sum += all[i + 4 + k];
                if (sum != all[i + 4 + len]) { i++; continue; }
                byte[] d = new byte[len];
                System.arraycopy(all, i + 4, d, 0, len);
                out.add(new Frame(all[i + 1] & 255, d));
                i += len + 5;
            }
            buf = new byte[all.length - i];
            System.arraycopy(all, i, buf, 0, buf.length);
            return out;
        }
    }
    private Proto() {}
}
