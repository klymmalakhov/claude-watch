package sim;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The sound around the watch. The microphone, the speaker and the person share one clock,
 * which runs {@link #speed} times faster than real time.
 */
public final class Room {
    public static final int SAMPLES_PER_MS = 16;

    public enum Talker {
        /** Waits for the beep, like a patient user. */
        AFTER_BEEP,
        /** Starts as soon as the app stops talking, like me. */
        AFTER_VOICE,
        /** After the first beep talks for 2 s, pauses for 2 s, and so on until the hang-up. */
        NON_STOP
    }

    public static volatile Talker talker;
    /** How many phrases the person will say. */
    public static volatile int phrases;
    public static volatile int phraseMs;
    /** Peak of the app's own sound in the microphone, 0 for no echo. */
    public static volatile int echo;
    public static volatile int speed;

    private static final List<Sound> spoken = new CopyOnWriteArrayList<>();
    private static final List<Sound> played = new CopyOnWriteArrayList<>();
    private static volatile long nonStopFrom;
    private static volatile long startNanos;

    private Room() {}

    /** From one moment on the clock to another. */
    public static final class Sound {
        private final long from;
        private volatile long to;

        private Sound(long from, long to) {
            this.from = from;
            this.to = to;
        }

        public void endAt(long ms) {
            to = ms;
        }
    }

    static void reset() {
        talker = Talker.AFTER_BEEP;
        phrases = 99;
        phraseMs = 2000;
        echo = 0;
        speed = 20;
        spoken.clear();
        played.clear();
        nonStopFrom = -1;
        startNanos = System.nanoTime();
    }

    /** Milliseconds since the start of the test, on the fast clock. */
    public static long clock() {
        return (System.nanoTime() - startNanos) / 1000 * speed / 1000;
    }

    public static void waitUntil(long ms) {
        try {
            while (clock() < ms) Thread.sleep(0, 300_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** The app's beep came out of the watch. */
    public static void beep(long start, long lengthMs) {
        Sim.log("beep");
        appSound(start, start + lengthMs);
        if (talker != Talker.AFTER_VOICE) speak(start + lengthMs + 300);
    }

    /** The app's voice, or a phrase it played back, came to an end. */
    public static void voiceEnded(long at) {
        if (talker == Talker.AFTER_VOICE) speak(at + 200);
    }

    /** Everything the app plays. With an echo the microphone hears it too. */
    public static Sound appSound(long from, long to) {
        Sound s = new Sound(from, to);
        played.add(s);
        return s;
    }

    private static void speak(long from) {
        if (talker == Talker.NON_STOP) {
            if (nonStopFrom < 0) nonStopFrom = from;
        } else if (phrases > 0) {
            phrases--;
            spoken.add(new Sound(from, from + phraseMs));
        }
    }

    /** What the microphone of the watch hears. */
    public static short sample(long index) {
        if (Sim.microphoneDead) return 0;
        long ms = index / SAMPLES_PER_MS;
        if (nonStopFrom >= 0 && ms >= nonStopFrom && (ms - nonStopFrom) % 4000 < 2000) return tone(3000, index);
        if (inside(spoken, ms)) return tone(3000, index);
        if (echo > 0 && inside(played, ms)) return tone(echo, index);
        return (short) (40 * Math.sin(index * 0.05));
    }

    private static short tone(int peak, long index) {
        return (short) (peak * Math.sin(index * 0.2));
    }

    private static boolean inside(List<Sound> sounds, long ms) {
        for (Sound s : sounds) {
            if (ms >= s.from && ms < s.to) return true;
        }
        return false;
    }
}
