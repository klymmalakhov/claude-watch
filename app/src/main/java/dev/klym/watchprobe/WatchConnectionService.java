package dev.klym.watchprobe;

import android.net.Uri;
import android.os.Bundle;
import android.telecom.Connection;
import android.telecom.ConnectionRequest;
import android.telecom.ConnectionService;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;

/** Creates the call object: for the redirected call from the watch or for a ring-back. */
public final class WatchConnectionService extends ConnectionService {
    @Override
    public Connection onCreateOutgoingConnection(PhoneAccountHandle account, ConnectionRequest request) {
        Uri to = request == null ? null : request.getAddress();
        int mode = WatchContacts.modeFor(to == null ? null : to.getSchemeSpecificPart());
        if (mode == WatchContacts.NONE) return Connection.createFailedConnection(new DisconnectCause(DisconnectCause.ERROR));
        if (WatchCall.current != null) {
            Report.log(this, "второй звонок отклонён: первый ещё идёт");
            return Connection.createFailedConnection(new DisconnectCause(DisconnectCause.BUSY));
        }
        Report.log(this, "Android отдал звонок часов приложению");
        WatchCall call = new WatchCall(getApplicationContext(), mode, true, true);
        call.setDialing();
        return call;
    }

    @Override
    public void onCreateOutgoingConnectionFailed(PhoneAccountHandle account, ConnectionRequest request) {
        // RingService.expectCall is still waiting and will ring back.
        Report.log(this, "Android не создал звонок для приложения");
    }

    @Override
    public Connection onCreateIncomingConnection(PhoneAccountHandle account, ConnectionRequest request) {
        Bundle flat = request == null ? null : request.getExtras();
        Bundle nested = flat == null ? null : flat.getBundle(TelecomManager.EXTRA_INCOMING_CALL_EXTRAS);
        Bundle ours = nested != null && nested.containsKey(RingService.EXTRA_MODE) ? nested : flat;
        int mode = ours == null ? WatchContacts.TALK : ours.getInt(RingService.EXTRA_MODE, WatchContacts.TALK);
        boolean fromWatch = ours != null && ours.getBoolean(RingService.EXTRA_WATCH, false);
        WatchCall call = new WatchCall(getApplicationContext(), mode, fromWatch, false);
        call.setRinging();
        return call;
    }

    @Override
    public void onCreateIncomingConnectionFailed(PhoneAccountHandle account, ConnectionRequest request) {
        RingService.giveUp(getApplicationContext(), "Android не создал обратный звонок");
    }
}
