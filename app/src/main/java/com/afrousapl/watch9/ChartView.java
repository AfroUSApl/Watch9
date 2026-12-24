package com.afrousapl.watch9;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** One day, midnight to midnight: bars for steps, joined dots for readings. */
class ChartView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int ink, line, color;
    private final boolean bars;
    private int[] v = {};
    ChartView(Context c, boolean bars, int color, int ink, int line) { super(c); this.bars = bars; this.color = color; this.ink = ink; this.line = line; }
    void set(int[] values, String what) { v = values; setContentDescription(what); invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, left = 34 * d, right = getWidth() - 6 * d, top = 8 * d, bottom = getHeight() - 20 * d;
        int lo = Integer.MAX_VALUE, hi = 0;
        for (int x : v) if (x > 0) { lo = Math.min(lo, x); hi = Math.max(hi, x); }
        p.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        if (hi == 0) { p.setColor(ink); p.setTextAlign(Paint.Align.CENTER); c.drawText(L.t("No readings"), getWidth() / 2f, getHeight() / 2f, p); return; }
        int min = bars ? 0 : Math.max(0, lo / 10 * 10 - (lo % 10 < 3 ? 10 : 0)), step = 10;
        for (int s = 1; (hi - min) > step * 3; ) { step = s % 3 == 1 ? step * 2 : s % 3 == 2 ? step * 5 / 2 : step * 2; s++; }
        int max = min + step * Math.max(1, (hi - min + step - 1) / step);
        for (int y = min; y <= max; y += step) {
            float py = bottom - (bottom - top) * (y - min) / (max - min);
            p.setColor(line); p.setStrokeWidth(d); c.drawLine(left, py, right, py, p);
            p.setColor(ink); p.setTextAlign(Paint.Align.RIGHT); c.drawText(String.valueOf(y), left - 5 * d, py + 4 * d, p);
        }
        for (int h = 0; h <= 24; h += 6) {
            p.setTextAlign(h == 0 ? Paint.Align.LEFT : h == 24 ? Paint.Align.RIGHT : Paint.Align.CENTER);
            c.drawText(String.format(L.numbers(), "%02d:00", h % 24), left + (right - left) * h / 24, getHeight() - 4 * d, p);
        }
        p.setColor(color);
        float w = (right - left) / v.length, px = 0, py = 0;
        int prev = -9;
        for (int i = 0; i < v.length; i++) {
            if (v[i] <= 0) continue;
            float x = left + w * (i + .5f), y = bottom - (bottom - top) * (v[i] - min) / (max - min);
            if (bars) c.drawRoundRect(x - w * .36f, y, x + w * .36f, bottom, 2 * d, 2 * d, p);
            else {
                if (i - prev <= 2) { p.setStrokeWidth(2 * d); c.drawLine(px, py, x, y, p); }
                c.drawCircle(x, y, 3 * d, p); prev = i; px = x; py = y;
            }
        }
    }
}
