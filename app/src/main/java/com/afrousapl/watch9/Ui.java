package com.afrousapl.watch9;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.View;
import android.widget.Button;

final class Ui {
    static boolean dark(Context c) { return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES; }
    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    static int accent(Context c) { return dark(c) ? 0xFF4CC79C : 0xFF0B6B50; }
    static int onAccent(Context c) { return dark(c) ? 0xFF08231A : 0xFFFFFFFF; }
    static int soft(Context c) { return dark(c) ? 0xFF25352E : 0xFFDDEDE6; }
    static Drawable round(Context c, int color, int radius) {
        GradientDrawable g = new GradientDrawable(), m = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(c, radius)); m.setColor(0xFFFFFFFF); m.setCornerRadius(dp(c, radius));
        return new RippleDrawable(ColorStateList.valueOf(dark(c) ? 0x33FFFFFF : 0x22000000), g, m);
    }
    static Button button(Context c, String s, boolean primary, View.OnClickListener a) {
        Button b = new Button(c);
        b.setText(s); b.setAllCaps(false); b.setTextSize(15); b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(primary ? onAccent(c) : accent(c)); b.setBackground(round(c, primary ? accent(c) : soft(c), 14));
        b.setStateListAnimator(null); b.setMinHeight(dp(c, 48)); b.setMinimumHeight(dp(c, 48)); b.setPadding(dp(c, 8), dp(c, 6), dp(c, 8), dp(c, 6)); b.setOnClickListener(a);
        return b;
    }
    static void bars(android.app.Activity a) {
        if (dark(a)) return;
        a.getWindow().setNavigationBarColor(0xFFF4F5F3);
        a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
    private Ui() {}
}
