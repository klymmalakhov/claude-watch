package android.media;

public class AudioDeviceInfo {
    public static final int TYPE_BLUETOOTH_SCO = 7;
    public static final int TYPE_BUILTIN_MIC = 15;

    private final int type;

    AudioDeviceInfo(int type) {
        this.type = type;
    }

    public int getType() {
        return type;
    }
}
