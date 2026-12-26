package android.media;

import sim.Room;
import sim.Sim;

/**
 * Follows the rule that broke 0.1.1: a streaming track is silent until its buffer is full
 * or stop() is called. release() cuts the sound off.
 */
public class AudioTrack {
    public static final int MODE_STATIC = 0;
    public static final int MODE_STREAM = 1;
    private static final int SECOND = 1000 * Room.SAMPLES_PER_MS;

    private int mode = MODE_STREAM;
    private int bufferFrames;
    private int written;
    private int peak;
    /** On the room clock, -1 while the track is silent. */
    private long startedAt = -1;
    private Room.Sound sound;
    private boolean playing;
    private boolean stopped;

    public static int getMinBufferSize(int rate, int channel, int encoding) {
        return 1280;
    }

    public int getBufferSizeInFrames() {
        return bufferFrames;
    }

    public void play() {
        playing = true;
        stopped = false;
        if (startedAt < 0 && (mode == MODE_STATIC || written >= bufferFrames)) begin();
    }

    private void begin() {
        startedAt = Room.clock();
        if (mode == MODE_STATIC) Room.beep(startedAt, written / Room.SAMPLES_PER_MS);
        else sound = Room.appSound(startedAt, Long.MAX_VALUE);
    }

    /** A streaming track blocks while its buffer is full. */
    public int write(short[] data, int offset, int count) {
        while (mode == MODE_STREAM && written - head() + count > bufferFrames) {
            if (startedAt < 0) begin();
            Room.waitUntil(Room.clock() + 5);
        }
        written += count;
        for (int i = offset; i < offset + count; i++) peak = Math.max(peak, Math.abs(data[i]));
        if (mode == MODE_STREAM && playing && startedAt < 0 && written >= bufferFrames) begin();
        return count;
    }

    private int head() {
        return startedAt < 0 ? 0 : (int) Math.min(written, (Room.clock() - startedAt) * Room.SAMPLES_PER_MS);
    }

    public int getPlaybackHeadPosition() {
        return stopped ? 0 : head();
    }

    public int reloadStaticData() {
        startedAt = -1;
        playing = false;
        return 0;
    }

    public void stop() {
        if (mode == MODE_STREAM && playing && startedAt < 0 && written > 0) begin();
        stopped = true;
    }

    public void release() {
        if (mode == MODE_STATIC) return;
        long ms = startedAt < 0 ? 0 : Math.min(written / Room.SAMPLES_PER_MS, Room.clock() - startedAt);
        if (sound != null) sound.endAt(startedAt + ms);
        if (written >= SECOND) {
            Sim.log("played " + written / SECOND + " s peak " + peak);
            Room.voiceEnded(startedAt + ms);
        } else if (ms >= 200) {
            Room.beep(startedAt, ms);
        } else {
            Sim.log("silent beep");
        }
    }

    public static class Builder {
        private final AudioTrack track = new AudioTrack();

        public Builder setAudioAttributes(AudioAttributes attributes) {
            return this;
        }

        public Builder setAudioFormat(AudioFormat format) {
            return this;
        }

        public Builder setBufferSizeInBytes(int bytes) {
            track.bufferFrames = bytes / 2;
            return this;
        }

        public Builder setTransferMode(int mode) {
            track.mode = mode;
            return this;
        }

        public AudioTrack build() {
            return track;
        }
    }
}
