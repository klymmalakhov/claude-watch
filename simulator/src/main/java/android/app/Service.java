package android.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;

import sim.Sim;

public abstract class Service extends Context {
    public static final int START_NOT_STICKY = 2;

    public abstract IBinder onBind(Intent intent);

    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_NOT_STICKY;
    }

    public void onDestroy() {}

    public final void startForeground(int id, Notification notification) {
        Sim.foreground = true;
    }

    public final void startForeground(int id, Notification notification, int type) {
        boolean microphone = (type & ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) != 0;
        if (microphone && !Sim.microphoneTypeAllowed) throw new SecurityException("microphone type refused");
        Sim.foreground = true;
        Sim.log("foreground " + type);
    }

    public final void stopSelf() {
        stopService(null);
    }
}
