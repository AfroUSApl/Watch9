package com.afrousapl.watch9;

import android.content.*;

/** Reconnects after a restart of the phone or an update of the app. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if ((Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a))
                && WatchService.prefs(c).getString("mac", null) != null && WatchService.prefs(c).getBoolean("on", false)) WatchService.start(c, WatchService.CONNECT);
    }
}
