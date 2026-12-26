package android.bluetooth;

import java.util.List;

public interface BluetoothProfile {
    int HEADSET = 1;

    List<BluetoothDevice> getConnectedDevices();

    interface ServiceListener {
        void onServiceConnected(int profile, BluetoothProfile proxy);

        void onServiceDisconnected(int profile);
    }
}
