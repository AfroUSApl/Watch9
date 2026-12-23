package com.afrousapl.watch9;

import android.app.Notification;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.*;
import java.util.*;

/** Passes phone notifications to the watch. */
public class NoticeService extends NotificationListenerService {
    private final Map<String, String> last = new LinkedHashMap<>();

    @Override public void onListenerConnected() { WatchService.log("Notification access is on"); }
    @Override public void onListenerDisconnected() { WatchService.log("Notification access is off"); }
    @Override public void onNotificationRemoved(StatusBarNotification s) { last.remove(s.getKey()); callOver(s.getKey()); }
    private String ringing;
    /** Clears the call screen on the watch when the call is answered, rejected or missed. */
    private void callOver(String key) {
        if (!key.equals(ringing)) return;
        ringing = null;
        WatchService.command(Proto.write(Proto.CALL, 0), "call over");
    }

    @Override public void onNotificationPosted(StatusBarNotification s) {
        Notification n = s.getNotification();
        String pkg = s.getPackageName();
        SharedPreferences p = WatchService.prefs(this);
        if (n == null || pkg.equals(getPackageName()) || !p.getBoolean("forward", true)) return;
        boolean call = Notification.CATEGORY_CALL.equals(n.category);
        if (call) {
            if (n.fullScreenIntent == null) callOver(s.getKey());
            if (n.fullScreenIntent == null || !p.getBoolean("calls", true)) return;   // only a ringing call has a full-screen screen
        } else {
            if (s.isOngoing() || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            if (Notification.CATEGORY_TRANSPORT.equals(n.category) || Notification.CATEGORY_PROGRESS.equals(n.category) || Notification.CATEGORY_SERVICE.equals(n.category)) return;
        }
        Set<String> seen = new TreeSet<>(p.getStringSet("seen", Collections.emptySet()));
        if (seen.add(pkg)) p.edit().putStringSet("seen", seen).apply();
        if (p.getStringSet("blocked", Collections.emptySet()).contains(pkg)) return;

        Bundle x = n.extras;
        String title = str(x.getCharSequence(Notification.EXTRA_TITLE)), text = str(x.getCharSequence(Notification.EXTRA_TEXT));
        if (title.isEmpty() && text.isEmpty()) return;
        String all = title + "\n" + text;
        if (all.equals(last.put(s.getKey(), all))) return;   // same text again, for example an updated icon
        if (last.size() > 100) last.remove(last.keySet().iterator().next());

        if (call) ringing = s.getKey();
        int type = call ? Proto.T_CALL : Proto.typeFor(pkg);
        if (type == Proto.T_OTHER) title = label(pkg) + (title.isEmpty() ? "" : " - " + title);
        WatchService.push(type, title, text.isEmpty() && call ? "Incoming call" : text, label(pkg));
    }
    private String label(String pkg) {
        try { PackageManager m = getPackageManager(); return m.getApplicationLabel(m.getApplicationInfo(pkg, 0)).toString(); }
        catch (Exception e) { return pkg.substring(pkg.lastIndexOf('.') + 1); }
    }
    private static String str(CharSequence c) { return c == null ? "" : c.toString().replace('\n', ' ').trim(); }
}
