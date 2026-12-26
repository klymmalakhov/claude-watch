package android.telecom;

import android.net.Uri;
import android.os.Bundle;

public class ConnectionRequest {
    private final Uri address;
    private final Bundle extras;

    ConnectionRequest(Uri address, Bundle extras) {
        this.address = address;
        this.extras = extras;
    }

    public Uri getAddress() {
        return address;
    }

    public Bundle getExtras() {
        return extras;
    }
}
