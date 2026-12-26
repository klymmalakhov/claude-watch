package android.os;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

import sim.Sim;

public class Handler {
    private final Set<ScheduledFuture<?>> pending = ConcurrentHashMap.newKeySet();

    public Handler(Looper looper) {}

    public final boolean post(Runnable r) {
        return postDelayed(r, 0);
    }

    public final boolean postDelayed(Runnable r, long delayMs) {
        pending.add(Sim.post(delayMs, r));
        return true;
    }

    public final void removeCallbacksAndMessages(Object token) {
        for (ScheduledFuture<?> f : pending) f.cancel(false);
        pending.clear();
    }
}
