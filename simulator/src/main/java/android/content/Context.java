package android.content;

import android.app.Service;
import android.content.pm.PackageManager;

import java.io.File;

import sim.Sim;

public class Context {
    public static final int MODE_PRIVATE = 0;

    public Context getApplicationContext() {
        return Sim.app;
    }

    public File getFilesDir() {
        return Sim.dir;
    }

    public ContentResolver getContentResolver() {
        return new ContentResolver();
    }

    public SharedPreferences getSharedPreferences(String name, int mode) {
        return new SimPreferences();
    }

    /** The app checks only the Bluetooth permission during a call. */
    public int checkSelfPermission(String permission) {
        return Sim.bluetoothPermission ? PackageManager.PERMISSION_GRANTED : PackageManager.PERMISSION_DENIED;
    }

    public <T> T getSystemService(Class<T> type) {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public ComponentName startForegroundService(Intent intent) {
        if (!Sim.serviceAllowed) throw new IllegalStateException("ForegroundServiceStartNotAllowedException");
        Sim.log("startForegroundService");
        Sim.post(20, () -> {
            if (Sim.service == null) Sim.service = create(intent.component);
            Sim.service.onStartCommand(intent, 0, 1);
            if (!Sim.foreground) throw new IllegalStateException("the service did not call startForeground()");
        });
        return new ComponentName(this, intent.component);
    }

    private static Service create(Class<?> type) {
        try {
            return (Service) type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean stopService(Intent intent) {
        Sim.post(5, () -> {
            Service running = Sim.service;
            if (running == null) return;
            Sim.service = null;
            Sim.foreground = false;
            running.onDestroy();
            Sim.log("service destroyed");
        });
        return true;
    }
}
