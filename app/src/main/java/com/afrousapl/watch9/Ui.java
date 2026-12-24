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
    // ---- the theme and the colour from Settings
    static final String[] THEMES = {"Same as phone", "Light", "Dark"}, TONES = {"Green", "Blue", "Purple", "Pink", "Orange", "Graphite"};
    static final int[] STYLES = {R.style.Tone_Green, R.style.Tone_Blue, R.style.Tone_Purple, R.style.Tone_Pink, R.style.Tone_Orange, R.style.Tone_Graphite};
    private static final int[] LIGHT = {0xFF0B6B50, 0xFF1F5FA8, 0xFF6A45B0, 0xFFB0306E, 0xFFA34A0B, 0xFF3F4A52}, DARK = {0xFF4CC79C, 0xFF7DB4F5, 0xFFB9A0F0, 0xFFF59AC4, 0xFFF5A564, 0xFFB5C0C8};
    private static int number(Context c, String k, int most) { return Math.max(0, Math.min(most, WatchService.prefs(c).getInt(k, 0))); }
    static int theme(Context c) { return number(c, "theme", 2); }
    static int tone(Context c) { return number(c, "tone", TONES.length - 1); }
    static int accent(Context c, int tone) { return (dark(c) ? DARK : LIGHT)[tone]; }
    static int accent(Context c) { return accent(c, tone(c)); }
    /** The given share of the chosen colour, mixed into another one. */
    private static int tint(Context c, int base, double part) {
        int a = accent(c), r = 0xFF;
        for (int s = 16; s >= 0; s -= 8) r = r << 8 | (int) Math.round((base >> s & 255) * (1 - part) + (a >> s & 255) * part);
        return r;
    }
    private static int pick(Context c, int greenDark, int greenLight, int dark, double darkPart, int light, double lightPart) {
        boolean d = dark(c);
        return tone(c) == 0 ? d ? greenDark : greenLight : tint(c, d ? dark : light, d ? darkPart : lightPart);
    }
    static int onAccent(Context c) { return pick(c, 0xFF08231A, 0xFFFFFFFF, 0xFF000000, .14, 0xFFFFFFFF, 0); }
    static int soft(Context c) { return pick(c, 0xFF25352E, 0xFFDDEDE6, 0xFF1C1F1E, .17, 0xFFFFFFFF, .14); }
    static int back(Context c) { return pick(c, 0xFF121614, 0xFFF4F5F3, 0xFF121313, .03, 0xFFF6F6F6, .02); }
    static int card(Context c) { return pick(c, 0xFF1B211E, 0xFFFFFFFF, 0xFF1C1D1D, .04, 0xFFFFFFFF, 0); }
    static int line(Context c) { return pick(c, 0xFF2E3733, 0xFFDBE0DC, 0xFF303232, .06, 0xFFDFDFDF, .04); }
    static Drawable round(Context c, int color, int radius) {
        GradientDrawable g = new GradientDrawable(), m = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(c, radius)); m.setColor(0xFFFFFFFF); m.setCornerRadius(dp(c, radius));
        return new RippleDrawable(ColorStateList.valueOf(dark(c) ? 0x33FFFFFF : 0x22000000), g, m);
    }
    static Button button(Context c, String s, boolean primary, View.OnClickListener a) {
        Button b = new Button(c);
        b.setText(L.t(s)); b.setAllCaps(false); b.setTextSize(15); b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(primary ? onAccent(c) : accent(c)); b.setBackground(round(c, primary ? accent(c) : soft(c), 14));
        b.setStateListAnimator(null); b.setMinHeight(dp(c, 48)); b.setMinimumHeight(dp(c, 48)); b.setPadding(dp(c, 8), dp(c, 6), dp(c, 8), dp(c, 6)); b.setOnClickListener(a);
        return b;
    }
    /** For buttons in a small card: one line, with smaller letters where the word is long. */
    static Button narrow(Button b) { b.setPadding(dp(b.getContext(), 4), dp(b.getContext(), 6), dp(b.getContext(), 4), dp(b.getContext(), 6)); b.setMaxLines(1); b.setAutoSizeTextTypeUniformWithConfiguration(9, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP); return b; }
    static void bars(android.app.Activity a) {
        a.getWindow().setNavigationBarColor(back(a)); a.getWindow().setStatusBarColor(back(a));
        if (dark(a)) return;
        a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
    private Ui() {}
}
