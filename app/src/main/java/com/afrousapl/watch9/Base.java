package com.afrousapl.watch9;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;

/** Gives every screen the theme and the colour that were chosen in Settings. */
abstract class Base extends Activity {
    @Override protected void attachBaseContext(Context c) {
        super.attachBaseContext(c);
        int t = Ui.theme(c);
        if (t == 0) return;                  // follow the phone
        Configuration o = new Configuration();
        o.fontScale = 0;                     // 0 = not set, so the phone's text size stays
        o.uiMode = (c.getResources().getConfiguration().uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | (t == 2 ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        applyOverrideConfiguration(o);
    }
    @Override protected void onCreate(Bundle b) {
        getTheme().applyStyle(Ui.STYLES[Ui.tone(this)], true);
        super.onCreate(b);
        if (getActionBar() != null) getActionBar().setBackgroundDrawable(new ColorDrawable(Ui.back(this)));
        Ui.bars(this);
    }
}
