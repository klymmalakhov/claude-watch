package sim;

import android.app.Service;
import android.content.Context;
import android.telecom.Connection;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * The phone and the watch around the app. A test flips the switches, dials and then checks
 * {@link #events}. The fake android.* classes read the switches and write the events.
 */
public final class Sim {
    // --- Switches. reset() sets them to a phone on which everything works. ---

    /** The watch is connected. */
    public static volatile boolean bluetooth;
    public static volatile boolean bluetoothPermission;
    public static volatile boolean locked;
    public static volatile boolean ttsWorks;
    /** The microphone returns zeros. */
    public static volatile boolean microphoneDead;
    /** Android lets the app start a foreground service from the background. */
    public static volatile boolean serviceAllowed;
    public static volatile boolean microphoneTypeAllowed;
    /** redirectCall() throws. */
    public static volatile boolean redirectRefused;
    /** Telecom delivers the redirected call to the app. */
    public static volatile boolean redirectDelivered;
    /** The phone takes the audio away from the watch once, 0.9 s after the answer. */
    public static volatile boolean dropAudioOnce;
    /** How many times Telecom says that an incoming call is not permitted yet. */
    public static volatile int busyTries;

    // --- State ---

    /** The watch thinks a call is in progress and refuses to dial. */
    public static volatile boolean watchBusy;
    /**
     * My best guess at the 0.1.0 bug: if a call starts within 2 s after the previous one,
     * its end never reaches the watch.
     */
    public static volatile boolean endLost;
    public static volatile long cancelledAt;

    public static volatile Connection connection;
    public static volatile Service service;
    public static volatile boolean foreground;
    public static volatile File dir;
    /** An exception on the main thread. */
    public static volatile Throwable crash;
    public static final Context app = new Context();
    public static final Map<String, Object> prefs = new ConcurrentHashMap<>();

    public static final List<String> events = Collections.synchronizedList(new ArrayList<>());
    /** When each event happened for the first time. */
    public static final Map<String, Long> first = new ConcurrentHashMap<>();

    private static final ScheduledExecutorService MAIN = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "main");
        t.setDaemon(true);
        return t;
    });

    private Sim() {}

    public static void reset(File filesDir) {
        bluetooth = bluetoothPermission = locked = ttsWorks = true;
        serviceAllowed = microphoneTypeAllowed = redirectDelivered = true;
        microphoneDead = redirectRefused = dropAudioOnce = false;
        busyTries = 0;

        watchBusy = endLost = foreground = false;
        cancelledAt = 0;
        connection = null;
        service = null;
        crash = null;
        dir = filesDir;
        prefs.clear();
        events.clear();
        first.clear();
        Room.reset();
    }

    public static void log(String event) {
        first.putIfAbsent(event, now());
        events.add(event);
    }

    public static long now() {
        return System.nanoTime() / 1_000_000;
    }

    /** Runs on the fake main thread. */
    public static ScheduledFuture<?> post(long delayMs, Runnable action) {
        return MAIN.schedule(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                crash = t;
                t.printStackTrace();
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }
}
