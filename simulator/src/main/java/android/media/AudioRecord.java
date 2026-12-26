package android.media;

import android.telecom.CallAudioState;
import android.telecom.Connection;

import sim.Room;
import sim.Sim;

public class AudioRecord {
    public static final int STATE_INITIALIZED = 1;
    private static final int ERROR_INVALID_OPERATION = -3;

    private long position = -1;
    private volatile boolean closed;

    public AudioRecord(int source, int rate, int channel, int encoding, int bufferBytes) {}

    public static int getMinBufferSize(int rate, int channel, int encoding) {
        return 1280;
    }

    public int getState() {
        return STATE_INITIALIZED;
    }

    public boolean setPreferredDevice(AudioDeviceInfo device) {
        return true;
    }

    public AudioDeviceInfo getRoutedDevice() {
        Connection call = Sim.connection;
        boolean watch = call != null && call.route() == CallAudioState.ROUTE_BLUETOOTH;
        return new AudioDeviceInfo(watch ? AudioDeviceInfo.TYPE_BLUETOOTH_SCO : AudioDeviceInfo.TYPE_BUILTIN_MIC);
    }

    public void startRecording() {
        position = Room.clock() * Room.SAMPLES_PER_MS;
        Sim.log("record");
    }

    /** Blocks until the samples have been "recorded", like the real one. */
    public int read(short[] out, int offset, int count) {
        if (closed || position < 0) return ERROR_INVALID_OPERATION;
        Room.waitUntil((position + count) / Room.SAMPLES_PER_MS);
        for (int i = 0; i < count; i++) out[offset + i] = Room.sample(position++);
        return count;
    }

    public void stop() {
        closed = true;
    }

    public void release() {
        closed = true;
    }
}
