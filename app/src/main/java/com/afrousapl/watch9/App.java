package com.afrousapl.watch9;

import android.app.Application;
import android.util.Log;

public class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        AppLog.init(this); L.load(this);
        Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            AppLog.crash(Log.getStackTraceString(e));
            if (old != null) old.uncaughtException(t, e);
        });
        AppLog.add("App started, version " + Updater.versionName(this));
    }
}
