package android.bluetooth;

import android.content.Context;

import sim.Sim;

public class BluetoothAdapter {
    public static BluetoothAdapter getDefaultAdapter() {
        return new BluetoothAdapter();
    }

    public boolean getProfileProxy(Context context, BluetoothProfile.ServiceListener listener, int profile) {
        Sim.post(5, () -> listener.onServiceConnected(profile, new BluetoothHeadset()));
        return true;
    }
}
