package dev.klym.watchprobe;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.telecom.CallRedirectionService;
import android.telecom.PhoneAccountHandle;

/**
 * Android asks this service about every outgoing call, including those dialled on the
 * watch, while the app holds the call redirection role. Only the app's two numbers are
 * handled. Any other call goes out unmodified and is not logged.
 *
 * <p>The call is redirected to the app's own phone account, so the watch sees one normal
 * call. The fallback cancels it and rings the watch back. Version 0.1.0 worked only that
 * way, and after the first call the watch refused to dial again.
 */
public final class RedirectService extends CallRedirectionService {
    /** When the watch dialled, for the timings in the report. */
    static volatile long dialledAt;
    /** Fallback: let the watch show its own call before it is cancelled. Telecom waits up to 5 s. */
    private static final long SHOW_MS = 1200;

    @Override
    public void onPlaceCall(Uri handle, PhoneAccountHandle account, boolean allowInteractiveResponse) {
        int mode = WatchContacts.modeFor(handle == null ? null : handle.getSchemeSpecificPart());
        if (mode == WatchContacts.NONE) {
            placeCallUnmodified();
            return;
        }
        dialledAt = SystemClock.elapsedRealtime();
        Context app = getApplicationContext();
        Report.log(app, "──── звонок на «" + WatchContacts.nameFor(mode) + "» пойман до сети");
        Report.caught(app);
        // Start the microphone service first. Once Telecom has the answer it unbinds this
        // service, and the app may no longer start one from the background.
        RingService.hold(app, mode);
        if (!RingService.ringsBack(app)) {
            try {
                redirectCall(handle, RingService.account(app), false);
                Report.result(app, Report.REDIRECT, true, "звонок принимает само приложение, в сеть не ушёл");
                RingService.expectCall(app, mode);
                return;
            } catch (RuntimeException e) {
                Report.log(app, "Android не принял передачу звонка приложению: " + e);
            }
        }
        cancelAndRingBack(app, mode);
    }

    /** If the process dies first, Telecom times out. The number is not a real line anyway. */
    private void cancelAndRingBack(final Context app, final int mode) {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    cancelCall();
                    Report.result(app, Report.REDIRECT, true, "звонок отменён, в сеть не ушёл");
                } finally {
                    RingService.ringSoon(app, mode, true);
                }
            }
        }, SHOW_MS);
    }
}
