package com.afrousapl.watch9;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** NJY / RuiYu frames: BC, command, control (1 read, 2 write, 3 reply), length, payload, checksum. No Android code here. */
final class Proto {
    static final int FIND = 0, NOTIFY = 11, PRODUCT = 60, FIRMWARE = 62, UI = 63, TIME = 67, BATTERY = 72, STEPS_DAY = 74,
            SLEEP = 79, HR_LIVE = 92, HR_DAY = 95, OX_DAY = 96, CAMERA = 100, PHONE_TYPE = 103, TODAY = 105, FIND_PHONE = 106, CALL = 111, FEATURES = 121;
    static final int T_OTHER = 0, T_CALL = 1, T_SMS = 3, T_WECHAT = 4, T_FACEBOOK = 6, T_MESSENGER = 7, T_TWITTER = 8, T_WHATSAPP = 11, T_KAKAO = 13;
    static final int[] FEATURE_BYTE = {16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 9, 10, 14};
    static final String[] FEATURE_NAME = {"Custom watch face", "Watch face library", "Bluetooth calls", "Find phone", "Find watch", "Heart rate",
            "Blood pressure", "Blood oxygen", "ECG", "Temperature", "Alarms", "Schedule", "Sit reminder", "Drink reminder", "Wash hands reminder",
            "Weather", "Women's health", "Medicine reminder", "QR codes", "GPS workouts", "Map", "Lyrics", "Video watch face"};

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
