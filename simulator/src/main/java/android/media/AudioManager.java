package android.media;

import java.util.Collections;
import java.util.List;

import sim.Sim;

public class AudioManager {
    public static final int MODE_NORMAL = 0;
    public static final int MODE_RINGTONE = 1;
    public static final int MODE_IN_CALL = 2;
    public static final int MODE_IN_COMMUNICATION = 3;
    public static final int GET_DEVICES_INPUTS = 1;

    public int getMode() {
        return Sim.connection != null && Sim.connection.isLive() ? MODE_IN_COMMUNICATION : MODE_NORMAL;
    }

    public void setMode(int mode) {
        Sim.log("setMode");
    }

    public AudioDeviceInfo[] getDevices(int flags) {
        AudioDeviceInfo phone = new AudioDeviceInfo(AudioDeviceInfo.TYPE_BUILTIN_MIC);
        AudioDeviceInfo watch = new AudioDeviceInfo(AudioDeviceInfo.TYPE_BLUETOOTH_SCO);
        return Sim.bluetooth ? new AudioDeviceInfo[] {phone, watch} : new AudioDeviceInfo[] {phone};
    }

    public AudioDeviceInfo getCommunicationDevice() {
        return null;
    }

    public List<AudioDeviceInfo> getAvailableCommunicationDevices() {
        return Collections.emptyList();
    }

    public boolean setCommunicationDevice(AudioDeviceInfo device) {
        Sim.log("setCommunicationDevice");
        return true;
    }

    public void startBluetoothSco() {}

    public void setBluetoothScoOn(boolean on) {}

    public boolean isBluetoothScoOn() {
        return false;
    }
}
