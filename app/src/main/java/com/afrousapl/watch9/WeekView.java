package com.afrousapl.watch9;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Seven bars, one a day, with the value above each. The last one is the day shown. */
class WeekView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color, ink, line;
    private final double base;   // value at the bottom of the bars
    private double[] v = {};
    private String[] top = {}, names = {};
    WeekView(Context c, int color, int ink, int line, double base) { super(c); this.base = base; this.color = color; this.ink = ink; this.line = line; }
    void set(double[] values, String[] labels, String[] days) { v = values; top = labels; names = days; setContentDescription(String.join(", ", labels)); invalidate(); }
    @Override protected void onDraw(Canvas c) {
        if (v.length == 0) return;
        float d = getResources().getDisplayMetrics().density, w = getWidth() / (float) v.length, t = 20 * d, b = getHeight() - 22 * d;
        double max = 0; for (double x : v) max = Math.max(max, x);
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(12 * d);
        if (max == 0) { p.setColor(ink); c.drawText(L.t("No readings this week"), getWidth() / 2f, getHeight() / 2f, p); return; }
        for (int i = 0; i < v.length; i++) {
            float x = w * (i + .5f), h = (float) ((b - t) * Math.max(0, v[i] - base) / (max + (base > 0 ? (max - base) * .15 : 0) - base));
            p.setColor(line); c.drawRoundRect(x - w * .28f, t, x + w * .28f, b, 6 * d, 6 * d, p);
            if (v[i] > 0) { p.setColor(color); p.setAlpha(i == v.length - 1 ? 255 : 165); c.drawRoundRect(x - w * .28f, b - Math.max(h, 6 * d), x + w * .28f, b, 6 * d, 6 * d, p); p.setAlpha(255); }
            p.setColor(ink); if (v[i] > 0) c.drawText(top[i], x, t - 6 * d, p);
            p.setTypeface(i == v.length - 1 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); c.drawText(names[i], x, getHeight() - 5 * d, p); p.setTypeface(Typeface.DEFAULT);
        }
    }
}
