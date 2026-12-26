package dev.klym.watchprobe;

/** 16-bit mono WAV header and PCM helpers. */
final class Wav {
    static final int HEADER = 44;

    private Wav() {}

    static byte[] header(long dataBytes, int rate) {
        byte[] h = new byte[HEADER];
        text(h, 0, "RIFF");
        int32(h, 4, 36 + dataBytes);
        text(h, 8, "WAVE");
        text(h, 12, "fmt ");
        int32(h, 16, 16);
        int16(h, 20, 1);
        int16(h, 22, 1);
        int32(h, 24, rate);
        int32(h, 28, rate * 2L);
        int16(h, 32, 2);
        int16(h, 34, 16);
        text(h, 36, "data");
        int32(h, 40, dataBytes);
        return h;
    }

    /** Loudest sample in little-endian PCM bytes. */
    static int peak(byte[] pcm, int len) {
        int peak = 0;
        for (int i = 0; i + 1 < len; i += 2) {
            int v = (short) ((pcm[i] & 0xff) | (pcm[i + 1] << 8));
            peak = Math.max(peak, Math.abs(v));
        }
        return peak;
    }

    static byte[] bytes(short[] pcm, int n) {
        byte[] out = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            out[2 * i] = (byte) pcm[i];
            out[2 * i + 1] = (byte) (pcm[i] >> 8);
        }
        return out;
    }

    /** Copy amplified towards the target peak, by maxGain at most. */
    static short[] louder(short[] pcm, int n, int target, int maxGain) {
        int peak = 0;
        for (int i = 0; i < n; i++) peak = Math.max(peak, Math.abs((int) pcm[i]));
        double gain = peak == 0 ? 1 : Math.min(maxGain, Math.max(1.0, (double) target / peak));
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            long v = Math.round(pcm[i] * gain);
            out[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, v));
        }
        return out;
    }

    /** Sine tone with 10 ms fades, so it does not click. */
    static short[] tone(int rate, int hz, int ms) {
        short[] out = new short[rate * ms / 1000];
        int edge = rate / 100;
        for (int i = 0; i < out.length; i++) {
            double fade = Math.min(1.0, Math.min(i, out.length - 1 - i) / (double) edge);
            out[i] = (short) Math.round(12000 * fade * Math.sin(2 * Math.PI * hz * i / rate));
        }
        return out;
    }

    private static void text(byte[] b, int at, String s) {
        for (int i = 0; i < s.length(); i++) b[at + i] = (byte) s.charAt(i);
    }

    private static void int32(byte[] b, int at, long v) {
        for (int i = 0; i < 4; i++) b[at + i] = (byte) (v >> (8 * i));
    }

    private static void int16(byte[] b, int at, int v) {
        b[at] = (byte) v;
        b[at + 1] = (byte) (v >> 8);
    }
}
