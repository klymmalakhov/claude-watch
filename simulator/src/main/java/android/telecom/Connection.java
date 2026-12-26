package android.telecom;

import android.net.Uri;

import sim.Sim;

public abstract class Connection {
    public static final int PROPERTY_SELF_MANAGED = 128;

    private volatile CallAudioState audio;
    private volatile boolean over;

    // --- For the simulator ---

    /** Where the sound of the call goes, 0 for nowhere. */
    public int route() {
        return audio == null || over ? 0 : audio.getRoute();
    }

    public boolean isLive() {
        return !over;
    }

    // --- Called by the app ---

    public static Connection createFailedConnection(DisconnectCause cause) {
        return new Failed();
    }

    static final class Failed extends Connection {}

    public final void setDialing() {
        Sim.log("dialing");
    }

    public final void setRinging() {
        Sim.log("ringing");
    }

    public final void setActive() {
        Sim.log("active");
        moveAudio(Sim.bluetooth ? CallAudioState.ROUTE_BLUETOOTH : CallAudioState.ROUTE_EARPIECE, 40);
        if (Sim.dropAudioOnce) moveAudio(CallAudioState.ROUTE_EARPIECE, 900);
    }

    public final void setDisconnected(DisconnectCause cause) {
        over = true;
        Sim.log("disconnected");
    }

    public final void destroy() {
        Sim.log("destroyed");
        Sim.watchBusy = Sim.endLost;
    }

    public final void setConnectionProperties(int properties) {
        Sim.log("self-managed");
    }

    public final void setAudioModeIsVoip(boolean voip) {
        Sim.log("voip audio");
    }

    public final void setAddress(Uri address, int presentation) {
        Sim.log("address " + address);
    }

    public final void setCallerDisplayName(String name, int presentation) {
        Sim.log("name " + name);
    }

    public final CallAudioState getCallAudioState() {
        return audio;
    }

    public final void setAudioRoute(int route) {
        Sim.log("ask route " + route);
        if (Sim.bluetooth) moveAudio(route, 30);
    }

    private void moveAudio(int route, long delayMs) {
        Sim.post(delayMs, () -> {
            if (over) return;
            int phoneOnly = CallAudioState.ROUTE_EARPIECE;
            audio = new CallAudioState(route, Sim.bluetooth ? phoneOnly | CallAudioState.ROUTE_BLUETOOTH : phoneOnly);
            onCallAudioStateChanged(audio);
        });
    }

    // --- Overridden by the app ---

    public void onCallAudioStateChanged(CallAudioState state) {}

    public void onShowIncomingCallUi() {}

    public void onAnswer() {}

    public void onReject() {}

    public void onDisconnect() {}

    public void onAbort() {}
}
