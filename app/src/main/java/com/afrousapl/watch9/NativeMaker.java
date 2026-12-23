package com.afrousapl.watch9;

import java.io.ByteArrayOutputStream;
import java.util.*;

/** Builds a complete face in the watch's own format (see NativeFace), laid out like the faces made for this watch. No Android code here. */
final class NativeMaker {
    /** What a number shows. The first digit of the code is the kind of element, the rest is the value. */
    static final int TIME = 0x101, SECONDS = 0x104, DAY = 0x109, STEPS = 0x200, KCAL = 0x201, DISTANCE = 0x202, HEART = 0x203, BATTERY = 0x209;
    static final int WEEKDAY = 1, DISTANCE_UNIT = 11;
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
    /** Digits 0 to 9, then the sign for the place it is used in: 11 point, 12 colon, 14 percent. */
    NativeMaker number(int what, int x, int y, int w, boolean centre, Glyph[] digits, Glyph point, Glyph colon, Glyph percent) {
        element(what >> 8, pics.size(), x, y, w, centre ? 1 : 0, what & 255, 17, 0);
        for (int i = 0; i < 17; i++) { Glyph g = i < 10 ? digits[i] : i == 11 ? point : i == 12 ? colon : i == 14 ? percent : null; pics.add(g == null ? new Pic() : glyph(g)); }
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
            while (data.size() % 4 != 0) data.write(0);
        }
        byte[] head = new byte[256];
        Arrays.fill(head, (byte) 255);
        byte[] name = ("BCSDIAL" + new java.text.SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(new Date())).getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        System.arraycopy(name, 0, head, 0, 21); head[21] = 1; head[22] = 1;
        int el = 16 * elements.size();
        le(head, 0x20, SERIAL, 2); le(head, 0x22, el, 4); le(head, 0x26, table.length, 4); le(head, 0x40, 256 + el + table.length + data.size(), 4);
        out.write(head, 0, 256);
        for (byte[] e : elements) out.write(e, 0, 16);
        out.write(table, 0, table.length); out.write(data.toByteArray(), 0, data.size());
        for (char c : "BCBC".toCharArray()) out.write(c);
        return out.toByteArray();
    }
    private static void le(byte[] b, int o, int v, int n) { for (int i = 0; i < n; i++) b[o + i] = (byte) (v >> 8 * i); }

    /** Packing 4: rows of {n: n colours, 128 + n: one colour n times}, with a table of {length 11 bits, start 21 bits}. */
    private static Pic solid(int[] px, int w, int h) {
        if (px.length != w * h) throw new IllegalArgumentException("picture size");
        int[][] rows = new int[h][w];
        for (int i = 0; i < px.length; i++) rows[i / w][i % w] = rgb565(px[i]);
        return pack(rows, w, h, false);
    }
    private Pic glyph(Glyph g) {
        int[][] rows = new int[g.h][g.w];
        for (int i = 0; i < g.a.length; i++) { int a = g.a[i] & 255; rows[i / g.w][i % g.w] = a == 0 ? 0 : a << 16 | color; }
        return pack(rows, g.w, g.h, true);
    }
    private static Pic pack(int[][] rows, int w, int h, boolean alpha) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] table = new byte[4 * h];
        for (int y = 0; y < h; y++) {
            int start = o.size(), x = 0;
            int[] r = rows[y];
            while (x < w) {
                int n = 1;
                while (x + n < w && n < 127 && r[x + n] == r[x]) n++;
                if (n > 2) { o.write(128 | n); pixel(o, r[x], alpha); x += n; continue; }
                int from = x;
                while (x < w && x - from < 127 && !(x + 2 < w && r[x] == r[x + 1] && r[x] == r[x + 2])) x++;
                o.write(x - from);
                for (int i = from; i < x; i++) pixel(o, r[i], alpha);
            }
            int len = o.size() - start;
            if (len > 2047) throw new IllegalStateException("row too long");
            le(table, 4 * y, len << 21 | 4 * h + start, 4);
        }
        Pic p = new Pic(); p.w = w; p.h = h; p.packing = alpha ? 3 : 4;
        p.data = Arrays.copyOf(table, table.length + o.size());
        System.arraycopy(o.toByteArray(), 0, p.data, table.length, o.size());
        return p;
    }
    private static void pixel(ByteArrayOutputStream o, int v, boolean alpha) { if (alpha) o.write(v >> 16); o.write(v >> 8); o.write(v); }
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
