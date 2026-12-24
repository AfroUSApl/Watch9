package com.afrousapl.watch9;

import android.app.*;
import android.content.*;

/** Reconnects after a restart of the phone or an update of the app. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(a) && WatchService.prefs(c).contains("newCode")) {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("update", L.t("App updates"), NotificationManager.IMPORTANCE_DEFAULT));
            nm.notify(3, new Notification.Builder(c, "update").setSmallIcon(R.drawable.ic_watch).setContentTitle(L.t("Watch9 updated to v" + Updater.versionName(c))).setContentText(L.t("Tap to see what's new")).setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(c, 3, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
        }
        if ((Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a))
                && WatchService.prefs(c).getString("mac", null) != null && WatchService.prefs(c).getBoolean("on", false)) WatchService.start(c, WatchService.CONNECT);
    }
}
