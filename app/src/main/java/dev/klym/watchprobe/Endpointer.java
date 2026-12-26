package dev.klym.watchprobe;

/**
 * End-of-speech detector, fed one frame at a time. Speech starts after a few loud
 * frames in a row and ends after a pause. No speech for a while gives SILENT.
 * Ported from AgentX (MIT), see NOTICE.txt.
 */
final class Endpointer {
    static final int WAITING = 0;
    static final int SPEAKING = 1;
    static final int DONE = 2;
    static final int SILENT = 3;
    static final int FULL = 4;

    private final int frameMs;
    private final int threshold;
    private final int startFrames;
    private final int silenceMs;
    private final int noSpeechMs;
    private final int maxMs;

    private int state = WAITING;
    private int elapsed;
    private int loudRun;
    private int quietMs;

    Endpointer(int frameMs, int threshold, int startFrames, int silenceMs, int noSpeechMs, int maxMs) {
        this.frameMs = frameMs;
        this.threshold = threshold;
        this.startFrames = startFrames;
        this.silenceMs = silenceMs;
        this.noSpeechMs = noSpeechMs;
        this.maxMs = maxMs;
    }

    int state() {
        return state;
    }

    int frame(int peak) {
        if (state != WAITING && state != SPEAKING) return state;
        elapsed += frameMs;
        boolean loud = peak > threshold;
        loudRun = loud ? loudRun + 1 : 0;
        if (state == WAITING) {
            if (loudRun >= startFrames) {
                state = SPEAKING;
                quietMs = 0;
            } else if (elapsed >= noSpeechMs) {
                state = SILENT;
            }
        } else {
            quietMs = loud ? 0 : quietMs + frameMs;
            if (quietMs >= silenceMs) state = DONE;
        }
        if (elapsed >= maxMs && (state == WAITING || state == SPEAKING)) {
            state = state == SPEAKING ? FULL : SILENT;
        }
        return state;
    }
}
