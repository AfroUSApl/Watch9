package com.afrousapl.watch9;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Sleep stages: awake at the top, light in the middle, deep at the bottom. Data: start, end, then (stage, minutes) pairs. */
class SleepView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int ink;
    private int[] v = {};
    SleepView(Context c, int ink) { super(c); this.ink = ink; }
    void set(int[] values) { v = values; invalidate(); }
    static final int[] COLOR = {0xFFE0A03C, 0xFF6FA8DC, 0xFF3D63B8};
    static int row(int stage) { return stage == 0 ? 0 : stage == 2 ? 2 : 1; }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, left = 44 * d, w = getWidth() - left - 6 * d, h = (getHeight() - 20 * d) / 3;
        p.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        int total = 0;
        for (int i = 3; i < v.length; i += 2) total += v[i];
        if (total == 0) { p.setColor(ink); p.setTextAlign(Paint.Align.CENTER); c.drawText(L.t("No sleep recorded"), getWidth() / 2f, getHeight() / 2f, p); return; }
        String[] names = L.all("Awake|sleep", "Light|sleep", "Deep|sleep");
        p.setColor(ink); p.setTextAlign(Paint.Align.LEFT);
        for (int r = 0; r < 3; r++) c.drawText(names[r], 0, h * r + h / 2 + 4 * d, p);
        c.drawText(clock(v[0]), left, getHeight() - 4 * d, p);
        p.setTextAlign(Paint.Align.RIGHT); c.drawText(clock(v[1]), left + w, getHeight() - 4 * d, p);
        float x = left;
        for (int i = 2; i + 1 < v.length; i += 2) {
            float e = x + w * v[i + 1] / total; int r = row(v[i]);
            p.setColor(COLOR[r]); c.drawRect(x, h * r + 4 * d, Math.max(e, x + d), h * (r + 1) - 4 * d, p); x = e;
        }
    }
    static String clock(int local) { long s = local & 0xFFFFFFFFL; return String.format(L.numbers(), "%02d:%02d", s / 3600 % 24, s / 60 % 60); }
}
