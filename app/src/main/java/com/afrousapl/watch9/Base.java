package com.afrousapl.watch9;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;

/** Gives every screen the theme, the colour and the language that were chosen in Settings. */
abstract class Base extends Activity {
    @Override protected void attachBaseContext(Context c) {
        super.attachBaseContext(c);
        L.load(c);
        Configuration o = new Configuration();
        o.fontScale = 0;                     // 0 = not set, so the phone's text size stays
        o.setLocale(L.locale());             // also sets right to left for Arabic
        int t = Ui.theme(c);                 // 0 follows the phone
        if (t != 0) o.uiMode = (c.getResources().getConfiguration().uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | (t == 2 ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        applyOverrideConfiguration(o);
    }
    @Override protected void onCreate(Bundle b) {
        getTheme().applyStyle(Ui.STYLES[Ui.tone(this)], true);
        super.onCreate(b);
        if (L.locale().getLanguage().equals("ar")) getWindow().getDecorView().setTextDirection(android.view.View.TEXT_DIRECTION_RTL);   // also for a line that starts with a number or a Latin name
        if (getActionBar() != null) getActionBar().setBackgroundDrawable(new ColorDrawable(Ui.back(this)));
        Ui.bars(this);
    }
}
