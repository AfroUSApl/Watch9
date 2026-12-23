package com.afrousapl.watch9;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Ring that fills up to the goal, with a number in the middle. */
class RingView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color, back, ink, mute;
    private float part;
    private String big = "", small = "";
    RingView(Context c, int color, int back, int ink, int mute) { super(c); this.color = color; this.back = back; this.ink = ink; this.mute = mute; }
    void set(float part, String big, String small) { this.part = Math.min(1, part); this.big = big; this.small = small; setContentDescription(big + " " + small); invalidate(); }
    @Override protected void onDraw(Canvas c) {
        float d = getResources().getDisplayMetrics().density, s = 16 * d, r = Math.min(getWidth(), getHeight()) / 2f - s, x = getWidth() / 2f, y = getHeight() / 2f;
        RectF o = new RectF(x - r, y - r, x + r, y + r);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s); p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(back); c.drawArc(o, 0, 360, false, p);
        if (part > 0) { p.setColor(color); c.drawArc(o, -90, Math.max(1, 360 * part), false, p); }
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
        p.setColor(ink); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(38 * d); c.drawText(big, x, y + 10 * d, p);
        p.setColor(mute); p.setTypeface(Typeface.DEFAULT); p.setTextSize(14 * d); c.drawText(small, x, y + 32 * d, p);
    }
}
