package com.afrousapl.watch9;

/**
 * Reads the pictures out of a Wearfit watch face (.bin). Such a file never goes to the watch itself, only its picture does.
 * Layout: number of records, then 20-byte records {type, 3 flags, x, y, width, height, palette offset, pixel offset}.
 * Palettes are RGB565, pixels are one byte each. First flag with 0x80: that many cells stacked in one tall image.
 * Second flag, low bits: digits in the number. Third flag, low bits: languages. Pixel offset 0: a plain box, its colour in the palette field.
 * No Android code here.
 */
final class FaceFile {
    static final int AMPM = 8, PICTURE = 9, LABEL = 0x0C, UNIT = 0x15, WEATHER = 0x17, BOX = 0x19, HAND = 0x1E, HAND2 = 0x1A, TAP = 0xFB, MOVING = 0xFD;
    /** Why the last file was refused, for the log. */
    static String why = "";
    int width, height;
    int[][] frames;                // the background, or every picture of a moving one
    int[] preview;                 // how the original face looks, with sample numbers

    private final byte[] b;
    private int type, cells, digits, languages, x, y, w, h, pal, px, colors;
    private FaceFile(byte[] b) { this.b = b; }

    private static FaceFile no(String s) { why = s; return null; }
    /** Loads record i. False when it is empty, or only an area to tap. */
    private boolean record(int i) {
        int o = 4 + 20 * i, f = b[o + 1] & 255;
        type = b[o] & 255; cells = f > 128 ? f & 127 : 1; digits = b[o + 2] & 15; languages = (b[o + 3] & 128) != 0 ? Math.max(1, b[o + 3] & 127) : 1;
        x = Proto.u16(b, o + 4); y = Proto.u16(b, o + 6); w = Proto.u16(b, o + 8); h = Proto.u16(b, o + 10);
        pal = (int) Proto.u32(b, o + 12); px = (int) Proto.u32(b, o + 16); colors = (px - pal) / 2;
        return w > 0 && h > 0 && type != TAP;
    }
    private boolean moving() { return type == MOVING || type >= 0xF0 && cells > 1 && w >= 100 && h / cells >= 100; }

    /** Returns null if this is not such a file, so nothing unknown is ever used. */
    static FaceFile read(byte[] b) {
        why = "";
        if (b.length < 100 || b.length > 5_000_000) return no("size");
        int n = b[0] & 255;
        if (n < 1 || b[1] != 0 || b[2] != 0 || b[3] != 0 || 4 + 20 * n > b.length) return no("start");
        FaceFile f = new FaceFile(b);
        int right = 0, bottom = 0, stacked = 0, single = 0, useful = 0;
        boolean full = false;
        for (int i = 0; i < n; i++) {
            if (!f.record(i)) continue;
            if (f.type == HAND || f.type == HAND2) continue;   // hands are stored in another way and only sketched
            String at = "part " + i + " type " + f.type + ": ";
            if (f.w > 600 || f.h > 20000 || f.h % f.cells != 0 || f.x > 600 || f.y > 600) return no(at + "size " + f.w + " x " + f.h + " / " + f.cells);
            if (f.px != 0 && (f.pal < 4 + 20 * n || f.px <= f.pal || f.px - f.pal > 512 || (f.px - f.pal) % 2 != 0 || f.px + (long) f.w * f.h > b.length)) return no(at + "offsets");
            right = Math.max(right, f.x + f.w); bottom = Math.max(bottom, f.y + f.h / f.cells);
            if (f.moving()) { if (f.cells > 1) stacked = Math.max(stacked, f.cells); else single++; }
            if (f.type == PICTURE || f.type == BOX || f.moving()) useful++;
            if (i == 0 && (f.type == PICTURE || f.moving()) && f.w >= 100 && f.h / f.cells >= 100 && f.x == 0 && f.y == 0) { full = true; f.width = f.w; f.height = f.h / f.cells; }
        }
        if (useful == 0) return no("no picture");
        // Without one big background the face is put together from pieces on a black screen.
        if (!full) { f.width = Math.max(240, right); f.height = f.width == 240 ? Math.max(280, bottom) : bottom; }
        if (f.width > 600 || f.height < 100 || f.height > 600) return no("screen " + f.width + " x " + f.height);
        int count = Math.max(1, Math.max(stacked, single));
        if ((long) count * f.width * f.height > 12_000_000) return no("too many pictures: " + count);
        f.frames = new int[count][];
        for (int k = 0; k < count; k++) {
            int[] to = f.frames[k] = f.black();
            for (int i = 0, turn = 0; i < n; i++) {
                if (!f.record(i)) continue;
                if (f.moving()) {
                    if (f.cells > 1 ? k < f.cells : turn++ == k) if (!f.draw(to, f.cells > 1 ? k : 0, true)) return no("part " + i + ": colours");
                } else if (i == 0 && full) { if (!f.draw(to, 0, true)) return no("part 0: colours"); }
                else if (!full && (f.type == BOX || f.type == PICTURE && f.w >= 30 && f.h >= 30)) f.draw(to, 0, false);
            }
        }
        f.preview = f.frames[0].clone();
        if (full) f.removeColon(n);
        int[] seen = new int[512];
        for (int i = 0; i < n; i++) {
            if (!f.record(i) || f.moving() || i == 0 && full) continue;
            int t = f.type, turn = seen[f.cells == 10 ? 256 + t : t]++, l = f.languages;
            if (t == HAND || t == HAND2) { f.hand(i); continue; }
            if (t == PICTURE || t == BOX) f.draw(f.preview, 0, false);
            else if (f.px == 0) continue;                                           // minus signs
            else if (f.cells == 10 && f.digits > 0) {                               // numbers, last digit first
                int d = turn % f.digits, v = t == 0x13 ? turn / f.digits % 2 == 0 ? 7 : 30 : sample(t);   // 0x13: sleep, hours then minutes
                for (int k = 0; k < d; k++) v /= 10;
                if (v > 0 || d == 0 || t <= 3) f.draw(f.preview, v % 10, false);
            } else if (f.cells == 7 || f.cells == 12) { if (turn % l == l - 1) f.draw(f.preview, f.cells == 7 ? 2 : 11, false); }   // weekday or month, last language is English
            else if (t == 0x0B && f.cells == 11) f.draw(f.preview, 8, false);       // battery bar
            else if (t == LABEL) { if (turn % l == l - 1) f.draw(f.preview, 0, false); }
            else if (t == AMPM) { if (turn % (2 * l) == 2 * l - 2) f.draw(f.preview, 0, false); }
            else if (t == UNIT) { if (turn % (2 * l) == 2 * l - 1) f.draw(f.preview, 0, false); }
            else if (t == WEATHER && turn == 0) f.draw(f.preview, 0, false);
        }
        return f;
    }
    private static int sample(int type) {
        switch (type) {
            case 0: return 10; case 1: return 9; case 2: return 23; case 3: return 12;
            case 0x0B: return 80; case 0x0E: return 6825; case 0x0F: return 236; case 0x10: return 72; case 0x14: return 4;
            case 0x16: case 0xFA: return 18;
            default: return 0;
        }
    }
    /** Sketches a clock hand for 10:09, so the preview shows that the original has hands. */
    private void hand(int i) {
        int o = 4 + 20 * i, kind = type == HAND ? (b[o + 1] & 255) - 12 : b[o + 3] & 255;
        if (kind < 0 || kind > 2) return;                                            // round ends
        double turn = new double[]{10.15 / 12, 9 / 60.0, 0.5}[kind] * 2 * Math.PI, len = type == HAND ? h : w * .8, thick = kind == 2 ? 1 : 2.5;
        for (int edge = kind == 2 ? 0 : 1; edge >= 0; edge--) for (double d = 0; d < len; d += .5) for (double e = -thick - edge; e <= thick + edge; e += .5) {
            int px = (int) Math.round(x + Math.sin(turn) * d + Math.cos(turn) * e), py = (int) Math.round(y - Math.cos(turn) * d + Math.sin(turn) * e);
            if (px >= 0 && py >= 0 && px < width && py < height) preview[py * width + px] = kind == 2 ? 0xFFE53935 : edge == 1 ? 0xFF303030 : 0xFFFFFFFF;
        }
    }
    /** Some backgrounds have the ":" between hours and minutes painted in. The watch draws its own clock, so it is painted over. */
    private void removeColon(int n) {
        int hx = -1, hw = 0, mx = 9999, my = -1, hy = -1, dh = 0;
        for (int i = 0; i < n; i++) {
            if (!record(i) || cells != 10) continue;
            if (type == 0 && x > hx) { hx = x; hw = w; hy = y; dh = h / 10; }
            if (type == 1 && x < mx) { mx = x; my = y; }
        }
        int from = hx + hw - 3, to = mx + 2;
        if (hx < 0 || hy != my || mx - hx - hw < 1 || mx - hx - hw > 40 || from < 1 || to + 1 >= width || hy + dh > height) return;
        for (int[] f : frames) {
            boolean[] odd = new boolean[width * height];
            int count = 0;
            for (int r = hy; r < hy + dh; r++) for (int c = from; c <= to; c++) if (far(f[r * width + c], mix(f, r, from - 1, to + 1, c))) { odd[r * width + c] = true; count++; }
            if (count == 0 || count > dh * (to - from + 1) * 4 / 10) continue;       // nothing there, or simply a lively picture
            for (int r = hy; r < hy + dh; r++) for (int c = from; c <= to; c++) {
                boolean near = false;
                for (int q = Math.max(0, r - 2); q <= Math.min(height - 1, r + 2) && !near; q++) for (int p = c - 2; p <= c + 2; p++) if (p >= 0 && p < width && odd[q * width + p]) { near = true; break; }
                if (near) f[r * width + c] = mix(f, r, from - 1, to + 1, c);
            }
        }
    }
    private int mix(int[] f, int r, int a, int z, int c) {
        int p = f[r * width + a], q = f[r * width + z], out = 0xFF;
        for (int s = 16; s >= 0; s -= 8) out = out << 8 | ((p >> s & 255) * (z - c) + (q >> s & 255) * (c - a)) / (z - a);
        return out;
    }
    private static boolean far(int p, int q) { return Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255)) > 110; }
    private int[] black() { int[] a = new int[width * height]; java.util.Arrays.fill(a, 0xFF000000); return a; }
    /** Draws one cell of the current record. Pure black is see-through except in a background. False if a pixel has no colour. */
    private boolean draw(int[] to, int cell, boolean solid) {
        int ch = h / cells, from = px + cell * ch * w;
        for (int r = 0; r < ch; r++) for (int c = 0; c < w; c++) {
            int v = px == 0 ? 0 : b[from + r * w + c] & 255;
            if (px != 0 && v >= colors) { if (solid) return false; continue; }
            int rgb565 = px == 0 ? pal : Proto.u16(b, pal + 2 * v);
            if (rgb565 == 0 && !solid || x + c >= width || y + r >= height) continue;
            to[(y + r) * width + x + c] = color(rgb565);
        }
        return true;
    }
    private static int color(int v) { return 0xFF000000 | (v >> 11 & 31) * 255 / 31 << 16 | (v >> 5 & 63) * 255 / 63 << 8 | (v & 31) * 255 / 31; }
}
