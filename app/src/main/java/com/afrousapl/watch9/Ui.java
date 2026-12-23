package com.afrousapl.watch9;

import android.content.Context;
import android.content.res.Configuration;

final class Ui {
    static boolean dark(Context c) { return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES; }
    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    private Ui() {}
}
