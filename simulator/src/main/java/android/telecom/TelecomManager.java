package android.telecom;

import android.os.Bundle;

import dev.klym.watchprobe.WatchConnectionService;
import sim.Sim;

public class TelecomManager {
    public static final String EXTRA_INCOMING_CALL_EXTRAS = "android.telecom.extra.INCOMING_CALL_EXTRAS";
    public static final int PRESENTATION_ALLOWED = 1;
    /** See {@link Sim#endLost}. */
    private static final long BLUETOOTH_UNBIND_MS = 2000;

    public void registerPhoneAccount(PhoneAccount account) {}

    public boolean isIncomingCallPermitted(PhoneAccountHandle account) {
        return Sim.busyTries-- <= 0;
    }

    public void addNewIncomingCall(PhoneAccountHandle account, Bundle extras) {
        Sim.log("incoming");
        Sim.watchBusy = true;
        Sim.endLost = Sim.cancelledAt != 0 && Sim.now() - Sim.cancelledAt < BLUETOOTH_UNBIND_MS;
        Sim.post(80, () -> {
            ConnectionRequest request = new ConnectionRequest(null, extras);
            Connection call = new WatchConnectionService().onCreateIncomingConnection(account, request);
            Sim.connection = call;
            call.onShowIncomingCallUi();
        });
    }
}
