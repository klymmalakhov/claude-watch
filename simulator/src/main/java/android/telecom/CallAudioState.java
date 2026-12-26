package android.telecom;

public class CallAudioState {
    public static final int ROUTE_EARPIECE = 1;
    public static final int ROUTE_BLUETOOTH = 2;

    private final int route;
    private final int supported;

    CallAudioState(int route, int supported) {
        this.route = route;
        this.supported = supported;
    }

    public int getRoute() {
        return route;
    }

    public int getSupportedRouteMask() {
        return supported;
    }

    public static String audioRouteToString(int route) {
        return route == ROUTE_BLUETOOTH ? "BLUETOOTH" : "EARPIECE";
    }
}
