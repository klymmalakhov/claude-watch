package android.bluetooth;

import android.telecom.CallAudioState;
import android.telecom.Connection;

import java.util.Collections;
import java.util.List;

import sim.Sim;

public class BluetoothHeadset implements BluetoothProfile {
    @Override
    public List<BluetoothDevice> getConnectedDevices() {
        return Sim.bluetooth ? Collections.singletonList(new BluetoothDevice()) : Collections.emptyList();
    }

    public boolean isAudioConnected(BluetoothDevice device) {
        Connection call = Sim.connection;
        return call != null && call.route() == CallAudioState.ROUTE_BLUETOOTH;
    }
}
