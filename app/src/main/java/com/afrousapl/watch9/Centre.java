package com.afrousapl.watch9;

/** Moves a picture so that one spot of it lands in the middle of the screen, where the watch turns the analog hands. No Android code here. */
final class Centre {
    private Centre() {}
    /**
     * The picture must keep covering the whole screen, so it is zoomed in when the spot is off the middle.
     * @param w,h size of the view  @param pw,ph size of the picture  @param x,y,scale where the picture is now  @param most the largest zoom  @param ax,ay the spot, on the view
     * @return {scale, x, y}, or null when the spot is too close to the edge of the picture
     */
    static float[] on(float w, float h, float pw, float ph, float x, float y, float scale, float most, float ax, float ay) {
        float px = (ax - x) / scale, py = (ay - y) / scale, nx = Math.min(px, pw - px), ny = Math.min(py, ph - py);
        if (!(nx > 0 && ny > 0)) return null;
        float s = Math.max(scale, Math.max(w / 2 / nx, h / 2 / ny));
        return s > most ? null : new float[]{s, w / 2 - px * s, h / 2 - py * s};
    }
}
