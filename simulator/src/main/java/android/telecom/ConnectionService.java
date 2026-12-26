package android.telecom;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

public abstract class ConnectionService extends Service {
    public Connection onCreateOutgoingConnection(PhoneAccountHandle account, ConnectionRequest request) {
        return null;
    }

    public void onCreateOutgoingConnectionFailed(PhoneAccountHandle account, ConnectionRequest request) {}

    public Connection onCreateIncomingConnection(PhoneAccountHandle account, ConnectionRequest request) {
        return null;
    }

    public void onCreateIncomingConnectionFailed(PhoneAccountHandle account, ConnectionRequest request) {}

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
