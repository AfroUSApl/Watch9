package com.afrousapl.watch9;

/**
 * Reads the pictures out of a Wearfit watch face (.bin). Such a file never goes to the watch itself, only its picture does.
 * Layout: number of records, then 20-byte records {type, 3 flags, x, y, width, height, palette offset, pixel offset};
 * palettes are RGB565, pixels are one byte each. No Android code here.
 */
final class FaceFile {
    static final int PICTURE = 9, WEEKDAY = 6;   // 0xF0 and above: moving background, its pictures stacked in one tall image
    int width, height;
    int[][] frames;                // the background, or every picture of a moving one
    int[] preview;

    /** Returns null if this is not such a file, so nothing unknown is ever used. */
    static FaceFile read(byte[] b) {
        if (b.length < 100 || b.length > 5_000_000) return null;
        int n = b[0] & 255;
        if (n < 1 || n > 60 || b[1] != 0 || b[2] != 0 || b[3] != 0 || 4 + 20 * n > b.length) return null;
        FaceFile f = new FaceFile();
        int[] seen = new int[256];
        int lastWeekday = -1;
        for (int i = 0; i < n; i++) if ((b[4 + 20 * i] & 255) == WEEKDAY) lastWeekday = i;
        for (int i = 0; i < n; i++) {
            int o = 4 + 20 * i, type = b[o] & 255, x = Proto.u16(b, o + 4), y = Proto.u16(b, o + 6), w = Proto.u16(b, o + 8), h = Proto.u16(b, o + 10);
            long pal = Proto.u32(b, o + 12), px = Proto.u32(b, o + 16);
            if (w < 1 || h < 1 || w > 600 || h > 8000 || pal < 4 + 20 * n || px <= pal || px - pal > 512 || (px - pal) % 2 != 0 || px + (long) w * h > b.length) return null;
            int colors = (int) (px - pal) / 2;
            if (i == 0) {
                int count = type >= 0xF0 ? b[o + 1] & 127 : 1;
                if (type != PICTURE && type < 0xF0 || count < 1 || h % count != 0) return null;
                h /= count;
                if (w < 100 || h < 100 || h > 600) return null;
                f.width = w; f.height = h; f.frames = new int[count][w * h];
                for (int k = 0; k < count * w * h; k++) {
                    int c = b[(int) px + k] & 255;
                    if (c >= colors) return null;
                    f.frames[k / (w * h)][k % (w * h)] = color(b, (int) pal + 2 * c);
                }
                f.preview = f.frames[0].clone();
                continue;
            }
            if (type == PICTURE) { f.draw(b, (int) pal, (int) px, colors, x, y, w, h); continue; }
            if (type == WEEKDAY && i != lastWeekday) continue;   // several languages on one spot: the last is English
            int cells = type == WEEKDAY ? 7 : 10, turn = seen[type]++;
            if (type > 2 && type != WEEKDAY || h % cells != 0) continue;   // other parts are left out of the preview
            int cell = type == WEEKDAY ? 2 : new int[][]{{0, 1}, {9, 0}, {4, 2}}[type][turn & 1], ch = h / cells;
            f.draw(b, (int) pal, (int) px + cell * ch * w, colors, x, y, w, ch);
        }
        return f;
    }
    private void draw(byte[] b, int pal, int px, int colors, int x, int y, int w, int h) {
        for (int r = 0; r < h; r++) for (int c = 0; c < w; c++) {
            int v = b[px + r * w + c] & 255;
            if (v != 0 && v < colors && x + c < width && y + r < height) preview[(y + r) * width + x + c] = color(b, pal + 2 * v);
        }
    }
    private static int color(byte[] b, int o) {
        int v = Proto.u16(b, o);
        return 0xFF000000 | (v >> 11) * 255 / 31 << 16 | (v >> 5 & 63) * 255 / 63 << 8 | (v & 31) * 255 / 31;
    }
    private FaceFile() {}
}
