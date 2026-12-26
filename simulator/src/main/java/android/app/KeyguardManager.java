package android.app;

import sim.Sim;

public class KeyguardManager {
    public boolean isKeyguardLocked() {
        return Sim.locked;
    }
}
