package com.afrousapl.watch9;

import android.content.Context;
import java.time.LocalDate;
import java.util.*;

/** Made-up data for the screenshots that GitHub takes. Used only in debug builds. */
final class Demo {
    static void fill(Context c) {
        Random r = new Random(9);
        LocalDate t = LocalDate.now();
        for (int d = 0; d < 7; d++) {
            int[] s = new int[24], h = new int[48], o = new int[48];
            for (int i = 7; i < 22; i++) s[i] = r.nextInt(5) == 0 ? 0 : 60 + r.nextInt(i == 8 || i == 15 ? 1900 : 650);
            for (int i = 0; i < 48; i++) { h[i] = (i < 14 ? 58 : 74) + r.nextInt(i < 14 ? 8 : 34); if (i % 3 == 0) o[i] = 95 + r.nextInt(5); }
            Health.put(c, Health.STEPS, t.minusDays(d), s); Health.put(c, Health.HR, t.minusDays(d), h); Health.put(c, Health.OX, t.minusDays(d), o);
            int a = 1798000000 / 86400 * 86400 + 21 * 3600 + 1800;
            int[] z = {a, a + 520 * 60, 1, 60, 2, 70 + r.nextInt(30), 1, 85, 0, 8, 1, 60, 2, 50, 1, 95, 2, 30, 1, 40};
            Health.put(c, Health.SLEEP, t.minusDays(d), z);
        }
        WatchService.steps = 6240; WatchService.metres = 4310; WatchService.kcal = 212; WatchService.heart = 78; WatchService.oxygen = 98;
        WatchService.info.put("Battery", "73%"); WatchService.info.put("Firmware", "NJY-N4Q-1.1.7");
        WatchService.features.put("Screen", "240 × 294"); WatchService.features.put("Heart rate", "Yes");
        WatchService.alarms = new int[][]{{1, 3, 0x3E, 7, 30}, {0, 1, 0, 9, 0}, new int[5], new int[5]};
        WatchService.sit = new int[]{1, 60, 9, 0, 18, 0}; WatchService.drink = new int[]{0, 90, 9, 0, 20, 0}; WatchService.wrist = new int[]{1, 0, 0, 0, 23, 59};
        WatchService.status = "Connected"; WatchService.ready = true;
        WatchService.prefs(c).edit().putString("town", "Ealing, Greater London, United Kingdom").putLong("weatherAt", System.currentTimeMillis())
                .putString("weather", "{\"current\":{\"temperature_2m\":8.2,\"weather_code\":61},\"daily\":{\"temperature_2m_min\":[4],\"temperature_2m_max\":[10]}}").apply();
    }
    private Demo() {}
}
