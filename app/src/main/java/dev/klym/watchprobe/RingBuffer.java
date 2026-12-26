package dev.klym.watchprobe;

/** The last N samples, addressed by index since the start. One thread writes, another reads. */
final class RingBuffer {
    private final short[] buf;
    private long end;

    RingBuffer(int samples) {
        buf = new short[samples];
    }

    synchronized void add(short[] in, int n) {
        for (int i = 0; i < n; i++) buf[(int) ((end + i) % buf.length)] = in[i];
        end += n;
        notifyAll();
    }

    synchronized long end() {
        return end;
    }

    /** Blocks until everything before sample "to" is written. False on timeout. */
    synchronized boolean await(long to, long ms) throws InterruptedException {
        long until = System.nanoTime() + ms * 1_000_000;
        while (end < to) {
            long left = (until - System.nanoTime()) / 1_000_000;
            if (left <= 0) return false;
            wait(left);
        }
        return true;
    }

    /** Samples [from, to). Overwritten and not yet written ones are zeros. */
    synchronized short[] copy(long from, long to) {
        short[] out = new short[(int) Math.max(0, to - from)];
        for (long i = Math.max(from, Math.max(0, end - buf.length)); i < Math.min(to, end); i++) {
            out[(int) (i - from)] = buf[(int) (i % buf.length)];
        }
        return out;
    }
}
