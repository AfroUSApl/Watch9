package com.afrousapl.watch9;

/**
 * A complete watch face made for this watch ("BCSDIAL"). It has its own digits and animation, and the watch runs it by itself.
 * It is only checked and previewed here, and sent to the watch exactly as it is.
 *
 * Layout: magic and date, at 0x20 {check u16, elements size u32, table size u32}, at 0x40 the length without the last four bytes ("BCBC").
 * At 0x100 the elements, 16 bytes: {kind, first picture, x u16, y u16, width u16, 0 u32, what it shows, number of pictures, speed, 0}.
 * Then the picture table, 12 bytes: {width u16, height u16, offset u32, packed u32}, then the pictures.
 * Kinds: 0 picture, 1 time or date (1 clock, 2 hour, 3 minute, 4 second, 5 full date, 7 month/day, 9 day), 2 live number (0 steps,
 * 1 calories, 2 distance, 3 heart rate, 8 battery, 9 battery with %), 3 one of several pictures (0 AM/PM, 1 weekday, 6 battery level,
 * 9 a word per language, 11 distance unit),
 * 4 moving, 5/6/7 hour, minute and second hand, 8 small preview, 10 area to tap (opens something on the watch, has no picture).
 * Plain pictures are RGB565, high byte first. Packed ones have the end of every row (3 bytes, high byte first), then runs
 * {0 n: n colours, 1 n: one colour n times, 2 n: one colour with n transparencies in percent, 3 n: skip n}. Packing 4 has a table of
 * {start 21 bits, length 11 bits} per row, then {n: n pixels, 128 + n: one pixel n times}; 3 is the same with opacity before each colour;
 * 8 is not packed, with opacity, rows filled up to 4 bytes. No Android code here.
 */
final class NativeFace {
    static String why = "";
    int width, height;
    boolean newer;         // packed in a way that firmware 1.1.7 does not know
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
        if (width == 0) for (int i = 0; i < n; i++) {        // no background: a moving picture fills the screen
            int o = 0x100 + 16 * i, p = b[o + 1] & 255;
            if (b[o] == 4 && p < pictures) { width = Math.max(width, Proto.u16(b, o + 2) + w(p)); height = Math.max(height, Proto.u16(b, o + 4) + h(p)); }
        }
        check(width >= 100 && height >= 100 && width <= 600 && height <= 600, "no background");
        int[] none = new int[width * height];
        for (int p = 0; p < pictures; p++) if (w(p) > 0 && h(p) > 0) { check(w(p) <= 600 && h(p) <= 600, "picture " + p + " size"); draw(none, p, 0, 0); }
        int moves = 1;
        for (int i = 0; i < n; i++) {
            int o = 0x100 + 16 * i, first = b[o + 1] & 255, count = b[o + 13] & 255;
            if (b[o] == 10) continue;
            check(first < pictures && (b[o] & 255) <= 10, "part " + i);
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
                else if (kind == 3) draw(to, p + (what == 1 && count >= 7 ? 3 : what == 6 ? Math.max(0, count - 2) : 0), x, y);
                else if (kind >= 5 && kind <= 7) {
                    int at = kind == 5 ? 50 : kind == 6 ? 9 : 35;       // ten past ten, in sixtieths of a turn
                    if (count == 16 && p + 16 <= pictures) mirrored(to, p, x, y, at); else { newer = true; turned(to, p, at / 60.0); }
                }
                else if ((kind == 1 || kind == 2) && w(p) > 0) {
                    String s = kind == 2 ? (what == 0 ? "6825" : what == 1 ? "236" : what == 2 ? "4.36" : what == 10 || what == 11 ? "12" : what == 8 ? "80" : what == 9 ? "80%" : "72")
                            : what == 1 ? "10:09" : what == 2 ? "10" : what == 3 ? "09" : what == 4 ? "52" : what == 5 ? "2026/12/23" : what == 7 ? "12/23" : "23";
                    int gap = b[o + 11] & 255, wide = -gap;
                    for (char c : s.toCharArray()) if (slot(p, c) < pictures) wide += w(slot(p, c)) + gap;
                    x += Math.max(0, all - wide) * Math.min(2, b[o + 10] & 255) / 2;
                    for (char c : s.toCharArray()) { int q = slot(p, c); if (q < pictures) { draw(to, q, x, y); x += w(q) + gap; } }
                }
            }
        }
    }
    private static int slot(int p, char c) { return c == '.' ? p + 11 : c == ':' ? p + 12 : c == '/' ? p + 13 : c == '%' ? p + 14 : p + c - '0'; }
    /** As firmware 1.1.7 does it: 16 pictures for a quarter of the dial, mirrored for the other three. */
    private void mirrored(int[] to, int first, int x, int y, int at) {
        int quarter = at < 16 ? 0 : at < 30 ? 1 : at < 45 ? 2 : 3, p = first + (quarter == 0 ? at : quarter == 2 ? at % 15 : 15 - at % 15), w = w(p), h = h(p);
        int[] under = new int[width * height];
        boolean right = quarter < 2, up = quarter == 0 || quarter == 3;
        for (int b = 0; b < height; b++) for (int a = 0; a < width; a++) { int c = right ? a : width - 2 - a, d = up ? b : height - 1 - b; if (c >= 0) under[d * width + c] = to[b * width + a]; }
        draw(under, p, x, y);
        for (int b = y; b < y + h && b < height; b++) for (int a = x; a < x + w && a < width; a++) { int c = right ? a : width - 2 - a, d = up ? b : height - 1 - b; if (c >= 0) to[d * width + c] = under[b * width + a]; }
    }
    /** Sketches a hand, turned around the middle of the screen. */
    private void turned(int[] to, int p, double part) {
        int w = w(p), h = h(p);
        if (w == 0) return;
        int[] own = new int[w * h];
        int oldW = width, oldH = height;
        width = w; height = h; draw(own, p, 0, 0); width = oldW; height = oldH;
        double a = part * 2 * Math.PI, cx = width / 2.0, cy = height / 2.0;
        int up = (int) Math.round(height / 2.0 - handTop(p));
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            double dx = x + .5 - cx, dy = y + .5 - cy, u = dx * Math.cos(a) + dy * Math.sin(a) + w / 2.0, v = -dx * Math.sin(a) + dy * Math.cos(a) + up;
            if (u < 0 || v < 0 || u >= w || v >= h) continue;
            int c = own[(int) v * w + (int) u];
            if ((c & 0xFFFFFF) != 0) to[y * width + x] = c;
        }
    }
    /** The hands are stored pointing up, already in place. */
    private int handTop(int p) { int n = (table - 0x100) / 16; for (int i = 0; i < n; i++) { int o = 0x100 + 16 * i; if (b[o] >= 5 && b[o] <= 7 && (b[o + 1] & 255) == p) return Proto.u16(b, o + 4); } return 0; }
    private int w(int p) { return Proto.u16(b, table + 12 * p); }
    private int h(int p) { return Proto.u16(b, table + 12 * p + 2); }
    /** Draws a picture and checks all of it on the way. */
    private void draw(int[] to, int p, int x0, int y0) {
        int w = w(p), h = h(p), at = data + (int) Proto.u32(b, table + 12 * p + 4);
        long packed = Proto.u32(b, table + 12 * p + 8);
        check(at >= data && (packed <= 1 || packed == 3 || packed == 4 || packed == 8), "picture " + p + " packing " + packed);
        if (packed == 0) { for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) put(to, x0 + x, y0 + y, big(at + 2 * (y * w + x)), 255); return; }
        if (packed > 1) newer = true;
        if (packed == 8) {
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) { int o = at + y * ((3 * w + 3) / 4 * 4) + 3 * x; put(to, x0 + x, y0 + y, big(o + 1), b[o] & 255); }
            return;
        }
        if (packed > 1) {
            int size = packed == 3 ? 3 : 2;
            for (int y = 0; y < h; y++) {
                long row = Proto.u32(b, at + 4 * y);
                int from = at + (int) (row & 0x1FFFFF), end = from + (int) (row >> 21), x = 0;
                check(end <= b.length - 4, "picture " + p + " row " + y);
                while (from < end) {
                    int c = b[from++] & 255, n = c & 127;
                    check(n > 0 && x + n <= w, "picture " + p + " row " + y);
                    for (int i = 0; i < n; i++) { put(to, x0 + x++, y0 + y, big(from + size - 2), size == 3 ? b[from] & 255 : 255); if (c < 128) from += size; }
                    if (c >= 128) from += size;
                }
                check(from == end && x == w, "picture " + p + " row " + y);
            }
            return;
        }
        int rows = at + 3 * h, from = rows;
        for (int y = 0; y < h; y++) {
            int end = rows + ((b[at + 3 * y] & 255) << 16 | big(at + 3 * y + 1)), x = 0;
            check(end >= from && end <= b.length - 4, "picture " + p + " row " + y);
            while (from < end) {
                int kind = b[from] & 255, n = b[from + 1] & 255; from += 2;
                check(kind <= 3 && x + n <= w, "picture " + p + " row " + y);
                if (kind == 3) x += n;
                else if (kind == 0) for (int i = 0; i < n; i++, from += 2) put(to, x0 + x++, y0 + y, big(from), 255);
                else { int c = big(from); from += 2; for (int i = 0; i < n; i++) put(to, x0 + x++, y0 + y, c, kind == 2 ? Math.max(0, 100 - (b[from++] & 255)) * 255 / 100 : 255); }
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
