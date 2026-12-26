package android.telecom;

public class DisconnectCause {
    public static final int ERROR = 1;
    public static final int LOCAL = 2;
    public static final int CANCELED = 4;
    public static final int REJECTED = 6;
    public static final int BUSY = 7;

    public DisconnectCause(int code) {}
}
