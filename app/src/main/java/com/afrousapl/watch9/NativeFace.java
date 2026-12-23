package com.afrousapl.watch9;

/**
 * A complete watch face made for this watch ("BCSDIAL"). It has its own digits and animation, and the watch runs it by itself.
 * It is only checked and previewed here, and sent to the watch exactly as it is.
 *
 * Layout: magic and date, at 0x20 {check u16, elements size u32, table size u32}, at 0x40 the length without the last four bytes ("BCBC").
 * At 0x100 the elements, 16 bytes: {kind, first picture, x u16, y u16, width u16, 0 u32, what it shows, number of pictures, speed, 0}.
 * Then the picture table, 12 bytes: {width u16, height u16, offset u32, packed u32}, then the pictures.
 * Plain pictures are RGB565, high byte first. Packed ones have the end of every row (3 bytes, high byte first), then runs
 * {0 n: n colours, 1 n: one colour n times, 2 n: one colour with n opacities, 3 n: skip n}. No Android code here.
 */
final class NativeFace {
    static String why = "";
    int width, height;
    int[][] frames;        // how it looks, with a sample time

    static boolean looksLike(byte[] b) { return b.length > 0x200 && new String(b, 0, 7, java.nio.charset.StandardCharsets.US_ASCII).equals("BCSDIAL"); }
    /** Returns null unless every part of the file makes sense. */
    static NativeFace read(byte[] b) {
        why = "";
        try { return new NativeFace(b); }
        catch (IllegalArgumentException | IndexOutOfBoundsException e) { why = String.valueOf(e.getMessage()); return null; }
    }
    private static void check(boolean ok, String s) { if (!ok) throw new IllegalArgumentException(s); }
    private final byte[] b;
    private final int table, pictures, data;

    private NativeFace(byte[] b) {
        this.b = b;
        check(looksLike(b) && b.length < 5_000_000, "start");
        long el = Proto.u32(b, 0x22), tl = Proto.u32(b, 0x26);
        check(Proto.u32(b, 0x40) + 4 == b.length && b[b.length - 4] == 'B' && b[b.length - 3] == 'C' && b[b.length - 2] == 'B' && b[b.length - 1] == 'C', "length or end");
        check(el >= 16 && el % 16 == 0 && el < 16 * 256 && tl >= 12 && tl % 12 == 0 && tl < 12 * 4000 && 0x100 + el + tl < b.length, "tables");
        int n = (int) el / 16;
        table = 0x100 + (int) el; pictures = (int) tl / 12; data = table + (int) tl;
        for (int i = 0; i < n; i++) if (b[0x100 + 16 * i] == 0) { int p = b[0x101 + 16 * i] & 255; width = w(p); height = h(p); break; }
        check(width >= 100 && height >= 100 && width <= 600 && height <= 600, "no background");
        int[] none = new int[width * height];
        for (int p = 0; p < pictures; p++) if (w(p) > 0 && h(p) > 0) { check(w(p) <= 600 && h(p) <= 600, "picture " + p + " size"); draw(none, p, 0, 0); }
        int moves = 1;
        for (int i = 0; i < n; i++) {
            int o = 0x100 + 16 * i, first = b[o + 1] & 255, count = b[o + 13] & 255;
            check(first < pictures, "part " + i);
            if (b[o] == 4) { check(first + count <= pictures, "part " + i); moves = Math.max(moves, Math.min(30, count)); }
        }
        frames = new int[moves][];
        for (int k = 0; k < moves; k++) {
            int[] to = frames[k] = new int[width * height];
            java.util.Arrays.fill(to, 0xFF000000);
            for (int i = 0; i < n; i++) {
                int o = 0x100 + 16 * i, kind = b[o] & 255, p = b[o + 1] & 255, x = Proto.u16(b, o + 2), y = Proto.u16(b, o + 4), all = Proto.u16(b, o + 6), what = b[o + 12] & 255, count = b[o + 13] & 255;
                if (kind == 0) draw(to, p, x, y);
                else if (kind == 4 && count > 0) draw(to, p + k % count, x, y);
                else if (kind == 3) draw(to, p + (count == 7 || count == 14 ? 3 : 0), x, y);
                else if (kind == 1 && w(p) > 0) {
                    int places = Math.max(1, all / w(p));
                    String s = what == 1 ? "10:09" : what == 9 ? "23" : "123456".substring(0, Math.min(6, places));
                    for (char c : s.toCharArray()) { int q = c == ':' ? p + 12 : p + c - '0'; if (q < pictures) { draw(to, q, x, y); x += w(q); } }
                }
            }
        }
    }
    private int w(int p) { return Proto.u16(b, table + 12 * p); }
    private int h(int p) { return Proto.u16(b, table + 12 * p + 2); }
    /** Draws a picture and checks all of it on the way. */
    private void draw(int[] to, int p, int x0, int y0) {
        int w = w(p), h = h(p), at = data + (int) Proto.u32(b, table + 12 * p + 4);
        long packed = Proto.u32(b, table + 12 * p + 8);
        check(at >= data && packed <= 1, "picture " + p);
        if (packed == 0) { for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) put(to, x0 + x, y0 + y, big(at + 2 * (y * w + x)), 255); return; }
        int rows = at + 3 * h, from = rows;
        for (int y = 0; y < h; y++) {
            int end = rows + ((b[at + 3 * y] & 255) << 16 | big(at + 3 * y + 1)), x = 0;
            check(end >= from && end <= b.length - 4, "picture " + p + " row " + y);
            while (from < end) {
                int kind = b[from] & 255, n = b[from + 1] & 255; from += 2;
                check(kind <= 3 && x + n <= w, "picture " + p + " row " + y);
                if (kind == 3) x += n;
                else if (kind == 0) for (int i = 0; i < n; i++, from += 2) put(to, x0 + x++, y0 + y, big(from), 255);
                else { int c = big(from); from += 2; for (int i = 0; i < n; i++) put(to, x0 + x++, y0 + y, c, kind == 2 ? b[from++] & 255 : 255); }
            }
            check(from == end && x == w, "picture " + p + " row " + y);
        }
    }
    private int big(int o) { return (b[o] & 255) << 8 | b[o + 1] & 255; }
    private void put(int[] to, int x, int y, int v, int a) {
        if (x >= width || y >= height) return;
        int o = to[y * width + x], out = 0xFF;
        int c = (v >> 11 & 31) * 255 / 31 << 16 | (v >> 5 & 63) * 255 / 63 << 8 | (v & 31) * 255 / 31;
        for (int s = 16; s >= 0; s -= 8) out = out << 8 | ((c >> s & 255) * a + (o >> s & 255) * (255 - a)) / 255;
        to[y * width + x] = out;
    }
}
