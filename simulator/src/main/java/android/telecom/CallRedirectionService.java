package android.telecom;

import android.app.Service;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;

import dev.klym.watchprobe.WatchConnectionService;
import sim.Sim;

public abstract class CallRedirectionService extends Service {
    public abstract void onPlaceCall(Uri handle, PhoneAccountHandle account, boolean allowInteractiveResponse);

    public final void placeCallUnmodified() {
        Sim.log("placed unmodified");
    }

    public final void cancelCall() {
        Sim.log("cancelled");
        Sim.cancelledAt = Sim.now();
        if (Sim.connection == null || !Sim.connection.isLive()) Sim.watchBusy = false;
    }

    /** Telecom either gives the call to the app's own ConnectionService or fails it. */
    public final void redirectCall(Uri handle, PhoneAccountHandle account, boolean confirmFirst) {
        if (handle == null || account == null || confirmFirst) throw new IllegalArgumentException();
        if (Sim.redirectRefused) throw new IllegalStateException("not allowed");
        Sim.log("redirected");
        if (!Sim.redirectDelivered) {
            Sim.post(300, () -> {
                Sim.log("call failed");
                Sim.cancelledAt = Sim.now();
                Sim.watchBusy = false;
            });
            return;
        }
        Sim.post(80, () -> {
            ConnectionRequest request = new ConnectionRequest(handle, new Bundle());
            Connection call = new WatchConnectionService().onCreateOutgoingConnection(account, request);
            if (call instanceof Connection.Failed) Sim.log("second call refused");
            else Sim.connection = call;
        });
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
