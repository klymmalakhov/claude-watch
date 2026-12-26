package dev.klym.watchprobe;

import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.telecom.CallAudioState;
import android.telecom.Connection;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccount;
import android.telecom.TelecomManager;

import java.util.Locale;

/**
 * One call between the app and the watch: the redirected call from the watch (direct)
 * or a ring-back. Audio routing follows AgentX (MIT), see NOTICE.txt: after each drop ask
 * Telecom for the Bluetooth route again, and do not touch the communication device while
 * Telecom manages it.
 */
@SuppressWarnings("deprecation") // CallAudioState still works and covers Android 10-13 too.
final class WatchCall extends Connection {
    static volatile WatchCall current;
    /** When the last call was created. Tells a call that never arrived from one that is over. */
    static volatile long createdAt;

    /** Gives the watch time to show the call. */
    private static final long AUTO_ANSWER_MS = 1000;
    private static final long ASK_GAP_MS = 500;
    private static final int MAX_ASKS = 10;

    final int mode;
    private final Context c;
    final boolean fromWatch;
    private final Handler main = new Handler(Looper.getMainLooper());

    private volatile boolean ended;
    private Session session;

    private volatile boolean onWatch;
    private volatile boolean everOnWatch;
    private int drops;
    private int asks;
    private long lastAsk;
    private long answeredAt;
    private long watchSince;
    private long watchMs;

    WatchCall(Context c, int mode, boolean fromWatch, boolean direct) {
        this.c = c;
        this.mode = mode;
        this.fromWatch = fromWatch;
        current = this;
        createdAt = SystemClock.elapsedRealtime();
        // A redirected call stays a normal phone call, with a call screen and a hang-up button.
        if (!direct) setConnectionProperties(PROPERTY_SELF_MANAGED);
        // Otherwise Android mutes the app's microphone during a phone call.
        setAudioModeIsVoip(true);
        // The dialled number, so the watch shows the contact name.
        setAddress(Uri.fromParts(PhoneAccount.SCHEME_TEL, WatchContacts.numberFor(mode), null), TelecomManager.PRESENTATION_ALLOWED);
        setCallerDisplayName(WatchContacts.nameFor(mode), TelecomManager.PRESENTATION_ALLOWED);
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                begin("приложение ответило само");
            }
        }, AUTO_ANSWER_MS);
    }

    @Override
    public void onShowIncomingCallUi() {
        Report.log(c, "часы звонят");
    }

    @Override
    public void onAnswer() {
        begin("ответ на часах или на экране звонка");
    }

    @Override
    public void onReject() {
        end(DisconnectCause.REJECTED, "звонок отклонён");
    }

    /** Hang-up on the watch or on the phone's call screen. */
    @Override
    public void onDisconnect() {
        if (!ended) Report.result(c, Report.HANG_UP, true, "сброс дошёл до приложения");
        end(DisconnectCause.LOCAL, "сброс на часах или на экране звонка");
    }

    @Override
    public void onAbort() {
        end(DisconnectCause.CANCELED, "звонок прерван системой");
    }

    private synchronized void begin(String how) {
        if (ended || session != null) return;
        setActive();
        answeredAt = SystemClock.elapsedRealtime();
        String took = fromWatch && RedirectService.dialledAt > 0
            ? String.format(Locale.ROOT, "через %.1f с после набора", (answeredAt - RedirectService.dialledAt) / 1000.0)
            : "звонок запущен с телефона";
        Report.result(c, Report.ANSWER, true, took + ", " + how);
        // Second attempt, in case the start from the background was refused.
        RingService.hold(c, mode);
        session = new Session(c, this);
        session.start();
    }

    // --- Audio route ---

    @Override
    public void onCallAudioStateChanged(CallAudioState state) {
        if (state == null) return;
        boolean bluetooth = state.getRoute() == CallAudioState.ROUTE_BLUETOOTH;
        long now = SystemClock.elapsedRealtime();
        Report.log(c, "звук: " + CallAudioState.audioRouteToString(state.getRoute()));
        if (bluetooth) {
            if (!onWatch) watchSince = now;
            onWatch = true;
            everOnWatch = true;
            asks = 0;
            return;
        }
        if (onWatch) {
            watchMs += now - watchSince;
            drops++;
        }
        onWatch = false;
        if (everOnWatch && !ended) holdWatch();
    }

    /** Asks for the Bluetooth route once a second, at most MAX_ASKS times per drop. */
    private void holdWatch() {
        if (ended || onWatch) return;
        CallAudioState s = getCallAudioState();
        boolean offered = s != null && (s.getSupportedRouteMask() & CallAudioState.ROUTE_BLUETOOTH) != 0;
        if (asks >= MAX_ASKS || !offered) {
            Report.log(c, "часы не вернули звук после " + asks + " просьб, Bluetooth " + (offered ? "доступен" : "недоступен"));
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (now - lastAsk >= ASK_GAP_MS) {
            asks++;
            lastAsk = now;
            setAudioRoute(CallAudioState.ROUTE_BLUETOOTH);
        }
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                holdWatch();
            }
        }, 1000);
    }

    boolean onWatchNow() {
        return onWatch;
    }

    /** Waits up to 1.5 s for the audio to come back to the watch. */
    void waitForWatch() throws InterruptedException {
        if (!everOnWatch || onWatch || ended) return;
        setAudioRoute(CallAudioState.ROUTE_BLUETOOTH);
        for (int i = 0; i < 15 && !onWatch && !ended; i++) Thread.sleep(100);
    }

    /** Tries the Telecom route, then AudioManager. False if no Bluetooth device took the audio. */
    boolean routeToWatch(AudioManager audio) throws InterruptedException {
        for (int i = 0; i < 30 && !ended; i++) {
            CallAudioState s = getCallAudioState();
            if (s != null && s.getRoute() == CallAudioState.ROUTE_BLUETOOTH) return true;
            if (i % 10 == 0 && s != null && (s.getSupportedRouteMask() & CallAudioState.ROUTE_BLUETOOTH) != 0) {
                setAudioRoute(CallAudioState.ROUTE_BLUETOOTH);
            }
            Thread.sleep(100);
        }
        if (ended || everOnWatch) return everOnWatch;
        Report.log(c, "Android не перевёл звук на часы сам, прошу через AudioManager");
        audio.setMode(AudioManager.MODE_IN_COMMUNICATION);
        if (Build.VERSION.SDK_INT >= 31) {
            for (AudioDeviceInfo d : audio.getAvailableCommunicationDevices()) {
                if (d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) return audio.setCommunicationDevice(d);
            }
            return false;
        }
        audio.startBluetoothSco();
        audio.setBluetoothScoOn(true);
        for (int i = 0; i < 40 && !ended; i++) {
            if (audio.isBluetoothScoOn()) return true;
            Thread.sleep(100);
        }
        return false;
    }

    // --- Hang-up ---

    void end(int cause, String why) {
        Session s;
        synchronized (this) {
            if (ended) return;
            ended = true;
            s = session;
        }
        main.removeCallbacksAndMessages(null);
        long now = SystemClock.elapsedRealtime();
        if (onWatch) watchMs += now - watchSince;
        Report.log(c, "звонок закончен: " + why);
        if (answeredAt > 0) {
            long total = Math.max(1, now - answeredAt);
            long share = Math.min(100, 100 * watchMs / total);
            Report.result(c, Report.ROUTE, share >= 90, share + "% времени из " + total / 1000 + " с, обрывов " + drops);
        }
        setDisconnected(new DisconnectCause(cause));
        destroy();
        if (current == this) current = null;
        PhoneState.logAfterCall(c);
        // The session stops the service itself, once the recording is saved.
        if (s != null) s.stop();
        else RingService.stop(c);
    }
}
