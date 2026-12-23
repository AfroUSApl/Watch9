package com.afrousapl.watch9;

import java.io.ByteArrayOutputStream;
import java.util.*;

/** Builds a complete face in the watch's own format (see NativeFace), laid out like the faces made for this watch. No Android code here.
 * Firmware NJY-N4Q-1.1.7 does not know packing 3 and 4 of the newest faces and shows noise (seen on the real watch), so 0 and 1 are used.
 * It knows packing 0, 1 and 2 only. It does not turn hands either: it wants 16 pictures of each, from 0 to 90 degrees, and mirrors them for the rest of the dial.
 */
final class NativeMaker {
    /** What a number shows. The first digit of the code is the kind of element, the rest is the value. */
    static final int TIME = 0x101, SECONDS = 0x104, DAY = 0x109, STEPS = 0x200, KCAL = 0x201, DISTANCE = 0x202, HEART = 0x203, BATTERY = 0x208, TEMPERATURE = 0x20A;
    static final int LEFT = 0, CENTRE = 1, RIGHT = 2;
    static final int WEEKDAY = 1, DISTANCE_UNIT = 11, WEATHER = 8;
    static final int SERIAL = 60009, MAX_BYTES = 1_090_000;
    /** A small picture of one colour: only its opacity is kept. */
    static final class Glyph { final int w, h; final byte[] a; Glyph(int w, int h, byte[] a) { this.w = w; this.h = h; this.a = a; } }
    private static final class Pic { int w, h, packing; byte[] data = {}; }

    private final int width, height, color;
    private final List<byte[]> elements = new ArrayList<>();
    private final List<Pic> pics = new ArrayList<>();
    NativeMaker(int width, int height, int rgb) { this.width = width; this.height = height; color = rgb565(rgb); }

    static int rgb565(int c) { return (c >> 8 & 0xF800) | (c >> 5 & 0x07E0) | (c >> 3 & 0x001F); }
    private void element(int kind, int first, int x, int y, int w, int align, int what, int count, int speed) {
        elements.add(new byte[]{(byte) kind, (byte) first, (byte) x, (byte) (x >> 8), (byte) y, (byte) (y >> 8), (byte) w, (byte) (w >> 8), 0, 0, (byte) align, 0, (byte) what, (byte) count, (byte) speed, 0});
    }
    /** The picture, or several that follow each other. Those after the first keep only what differs from it. */
    NativeMaker pictures(int[][] frames, int speed) {
        element(0, pics.size(), 0, 0, 0, 0, 0, 1, 0);
        pics.add(solid(frames[0], width, height));
        if (frames.length > 1) {
            element(4, pics.size(), 0, 0, 0, 0, 0, frames.length, speed);
            for (int[] f : frames) pics.add(changes(f, frames[0]));
        }
        return this;
    }
    /** Digits 0 to 9, then the sign for the place it is used in: 10 minus, 11 point, 12 colon. */
    NativeMaker number(int what, int x, int y, int w, int align, Glyph[] digits, Glyph minus, Glyph point, Glyph colon) {
        element(what >> 8, pics.size(), x, y, w, align, what & 255, 10 + (point == null ? 0 : 1) + (colon == null ? 0 : 1) + (minus == null ? 0 : 1), 0);
        for (int i = 0; i < 17; i++) { Glyph g = i < 10 ? digits[i] : i == 10 ? minus : i == 11 ? point : i == 12 ? colon : null; pics.add(g == null ? new Pic() : glyph(g)); }
        return this;
    }
    /** Seven days from Sunday. The watch has two languages, both get the same names. */
    NativeMaker weekday(int x, int y, Glyph[] days) { Glyph[] g = new Glyph[14]; for (int i = 0; i < 14; i++) g[i] = days[i % 7]; return choice(WEEKDAY, x, y, g); }
    /** The watch shows one of these pictures. */
    NativeMaker choice(int what, int x, int y, Glyph... g) {
        element(3, pics.size(), x, y, 0, 0, what, g.length, 0);
        for (Glyph q : g) pics.add(glyph(q));
        return this;
    }
    static final int HOUR_HAND = 5, MINUTE_HAND = 6, SECOND_HAND = 7;
    /** Pictures in full colour with soft edges, all of one size, of which the watch shows one. */
    NativeMaker choice(int what, int x, int y, int w, int h, int[][] argb) {
        element(3, pics.size(), x, y, 0, 0, what, argb.length, 0);
        for (int[] a : argb) pics.add(soft(a, w, h));
        return this;
    }
    static final int HAND_PICTURES = 16;
    /** A hand turned by 0, 6, 12 … 90 degrees, each picture of the same size with its corner at x, y. The watch mirrors them around the middle of the screen. Add hands last, so that they are on top. */
    NativeMaker hand(int kind, int x, int y, int w, int h, int[][] argb) {
        if (argb.length != HAND_PICTURES) throw new IllegalArgumentException("hand");
        element(kind, pics.size(), x, y, 0, 0, 0, HAND_PICTURES, 0);
        for (int[] a : argb) pics.add(soft(a, w, h));
        return this;
    }
    private static Pic soft(int[] argb, int w, int h) {
        if (argb.length != w * h) throw new IllegalArgumentException("picture size");
        int[] v = new int[argb.length];
        for (int i = 0; i < v.length; i++) v[i] = (argb[i] >>> 24) << 16 | rgb565(argb[i]);
        return pack(v, w, h);
    }
    byte[] build(int[] preview, int pw, int ph) {
        element(8, pics.size(), 0, 0, 0, 0, 0, 1, 0);
        pics.add(solid(preview, pw, ph));
        if (pics.size() > 255) throw new IllegalStateException("too many pictures");
        ByteArrayOutputStream data = new ByteArrayOutputStream(), out = new ByteArrayOutputStream();
        byte[] table = new byte[12 * pics.size()];
        for (int i = 0; i < pics.size(); i++) {
            Pic p = pics.get(i);
            if (p.w == 0) continue;
            le(table, 12 * i, p.w, 2); le(table, 12 * i + 2, p.h, 2); le(table, 12 * i + 4, data.size(), 4); le(table, 12 * i + 8, p.packing, 4);
            data.write(p.data, 0, p.data.length);
        }
        byte[] head = new byte[256];
        Arrays.fill(head, (byte) 255);
        byte[] name = ("BCSDIAL" + new java.text.SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(new Date())).getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        System.arraycopy(name, 0, head, 0, 21);
        int el = 16 * elements.size();
        le(head, 0x20, SERIAL, 2); le(head, 0x22, el, 4); le(head, 0x26, table.length, 4); le(head, 0x40, 256 + el + table.length + data.size(), 4);
        out.write(head, 0, 256);
        for (byte[] e : elements) out.write(e, 0, 16);
        out.write(table, 0, table.length); out.write(data.toByteArray(), 0, data.size());
        for (char c : "BCBC".toCharArray()) out.write(c);
        return out.toByteArray();
    }
    private static void le(byte[] b, int o, int v, int n) { for (int i = 0; i < n; i++) b[o + i] = (byte) (v >> 8 * i); }

    /** A full picture: packed when that makes it smaller, otherwise plain. */
    private static Pic solid(int[] px, int w, int h) {
        if (px.length != w * h) throw new IllegalArgumentException("picture size");
        int[] v = new int[px.length];
        for (int i = 0; i < v.length; i++) v[i] = 255 << 16 | rgb565(px[i]);
        Pic p = pack(v, w, h);
        if (p.data.length < 2 * v.length) return p;
        p.packing = 0; p.data = new byte[2 * v.length];
        for (int i = 0; i < v.length; i++) { p.data[2 * i] = (byte) (v[i] >> 8); p.data[2 * i + 1] = (byte) v[i]; }
        return p;
    }
    private Pic glyph(Glyph g) {
        int[] v = new int[g.a.length];
        for (int i = 0; i < v.length; i++) v[i] = (g.a[i] & 255) << 16 | color;
        return pack(v, g.w, g.h);
    }
    /** Transparency in percent of a pixel {opacity, colour}: 0 = solid, 100 = nothing. */
    private static int clear(int v) { return 100 - ((v >> 16) * 100 + 127) / 255; }
    private static int sort(int v) { int t = clear(v); return t >= 100 ? 3 : t > 0 ? 2 : 0; }
    /** Packing 1: the end of every row (3 bytes, high byte first), then runs {0 n: n colours, 1 n: one colour n times, 2 n: one colour, n transparencies, 3 n: skip n}. */
    private static Pic pack(int[] v, int w, int h) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] ends = new byte[3 * h];
        for (int y = 0; y < h; y++) {
            int at = y * w;
            for (int x = 0; x < w; ) {
                int kind = sort(v[at + x]), n = 1;
                if (kind == 3) { while (x + n < w && n < 255 && sort(v[at + x + n]) == 3) n++; o.write(3); o.write(n); }
                else if (kind == 2) {
                    while (x + n < w && n < 255 && sort(v[at + x + n]) == 2 && (v[at + x + n] & 0xFFFF) == (v[at + x] & 0xFFFF)) n++;
                    o.write(2); o.write(n); o.write(v[at + x] >> 8); o.write(v[at + x]);
                    for (int i = 0; i < n; i++) o.write(clear(v[at + x + i]));
                } else {
                    while (x + n < w && n < 255 && sort(v[at + x + n]) == 0 && (v[at + x + n] & 0xFFFF) == (v[at + x] & 0xFFFF)) n++;
                    if (n > 2) { o.write(1); o.write(n); o.write(v[at + x] >> 8); o.write(v[at + x]); }
                    else {
                        n = 1;
                        while (x + n < w && n < 255 && sort(v[at + x + n]) == 0 && !(x + n + 2 < w && (v[at + x + n] & 0xFFFF) == (v[at + x + n + 1] & 0xFFFF) && (v[at + x + n] & 0xFFFF) == (v[at + x + n + 2] & 0xFFFF) && sort(v[at + x + n + 1]) == 0 && sort(v[at + x + n + 2]) == 0)) n++;
                        o.write(0); o.write(n);
                        for (int i = 0; i < n; i++) { o.write(v[at + x + i] >> 8); o.write(v[at + x + i]); }
                    }
                }
                x += n;
            }
            int e = o.size(); ends[3 * y] = (byte) (e >> 16); ends[3 * y + 1] = (byte) (e >> 8); ends[3 * y + 2] = (byte) e;
        }
        Pic p = new Pic(); p.w = w; p.h = h; p.packing = 1;
        p.data = Arrays.copyOf(ends, ends.length + o.size());
        System.arraycopy(o.toByteArray(), 0, p.data, ends.length, o.size());
        return p;
    }
    /** Packing 1, as the animated faces use it: rows of {0 n: n colours, 3 n: skip n}. */
    private Pic changes(int[] px, int[] base) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] ends = new byte[3 * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; ) {
                int at = y * width + x, n = 1;
                boolean same = rgb565(px[at]) == rgb565(base[at]);
                while (x + n < width && n < 255 && (rgb565(px[at + n]) == rgb565(base[at + n])) == same) n++;
                o.write(same ? 3 : 0); o.write(n);
                if (!same) for (int i = 0; i < n; i++) { int v = rgb565(px[at + i]); o.write(v >> 8); o.write(v); }
                x += n;
            }
            int e = o.size(); ends[3 * y] = (byte) (e >> 16); ends[3 * y + 1] = (byte) (e >> 8); ends[3 * y + 2] = (byte) e;
        }
        Pic p = new Pic(); p.w = width; p.h = height; p.packing = 1;
        p.data = Arrays.copyOf(ends, ends.length + o.size());
        System.arraycopy(o.toByteArray(), 0, p.data, ends.length, o.size());
        return p;
    }
}
