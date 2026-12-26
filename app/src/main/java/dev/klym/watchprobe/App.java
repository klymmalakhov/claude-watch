package dev.klym.watchprobe;

import android.app.Application;
import android.util.Log;

/** Writes crashes to the report, next to the rest of the log. */
public final class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                Report.log(App.this, "СБОЙ ПРИЛОЖЕНИЯ: " + Log.getStackTraceString(e));
                if (system != null) system.uncaughtException(t, e);
            }
        });
        Report.startVersion(this);
        PhoneState.watch(this);
    }
}
