package com.afrousapl.watch9;

import android.content.*;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) && WatchService.prefs(c).getString("mac", null) != null) WatchService.start(c, WatchService.CONNECT);
    }
}
