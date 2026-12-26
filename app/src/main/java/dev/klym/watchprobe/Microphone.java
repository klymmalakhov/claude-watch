package dev.klym.watchprobe;

import android.media.AudioDeviceInfo;
import android.media.AudioRecord;

/**
 * Records the whole call into a ring buffer. Version 0.1.1 opened the microphone for
 * each phrase, after the beep, and lost the first words.
 */
final class Microphone implements Runnable {
    private static final int FRAME = Session.RATE / 50;
    /** Seconds to keep: the longest phrase plus what was said before the beep. */
    private static final int KEEP_S = 75;

    private final AudioRecord rec;
    private final RingBuffer ring = new RingBuffer(Session.RATE * KEEP_S);
    private volatile boolean open = true;
    private volatile int error;
    private volatile AudioDeviceInfo device;

    Microphone(AudioRecord rec) {
        this.rec = rec;
        rec.startRecording();
        new Thread(this, "watch-ear").start();
    }

    @Override
    public void run() {
        short[] frame = new short[FRAME];
        int frames = 0;
        try {
            while (open) {
                int got = rec.read(frame, 0, frame.length);
                if (got <= 0) {
                    error = got == 0 ? -1 : got;
                    break;
                }
                ring.add(frame, got);
                // Ask during the call: after the hang-up Android reports the phone's own microphone.
                if (frames++ % 25 == 0) device = rec.getRoutedDevice();
            }
            rec.stop();
        } catch (RuntimeException e) {
            error = -1;
        } finally {
            rec.release();
        }
    }

    void close() {
        open = false;
    }

    /** Index of the next sample. */
    long now() {
        return ring.end();
    }

    /** Waits until sample "to" is recorded. False if the microphone stopped or was silent for a second. */
    boolean await(long to) throws InterruptedException {
        return ring.await(to, error == 0 ? 1000 : 0);
    }

    short[] copy(long from, long to) {
        return ring.copy(from, to);
    }

    int peak(long from, long to) {
        int peak = 0;
        for (short v : ring.copy(from, to)) peak = Math.max(peak, Math.abs((int) v));
        return peak;
    }

    AudioDeviceInfo device() {
        return device;
    }

    int error() {
        return error;
    }
}
