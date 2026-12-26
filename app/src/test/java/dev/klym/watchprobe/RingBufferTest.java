package dev.klym.watchprobe;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class RingBufferTest {
    private final RingBuffer ring = new RingBuffer(100);

    @Test
    public void returnsEarlierSamples() {
        for (int from = 0; from < 250; from += 10) ring.add(samples(from, from + 10), 10);

        assertEquals(250, ring.end());
        assertArrayEquals(samples(170, 230), ring.copy(170, 230));
    }

    @Test
    public void missingSamplesAreZeros() {
        short[] loud = new short[150];
        Arrays.fill(loud, (short) 5);
        ring.add(loud, 100);
        ring.add(loud, 50);

        short[] expected = new short[120]; // 40..159, of which only 50..149 are in the buffer
        Arrays.fill(expected, 10, 110, (short) 5);
        assertArrayEquals(expected, ring.copy(40, 160));
        assertEquals("empty range", 0, ring.copy(90, 80).length);
    }

    @Test
    public void waitsForSamples() throws Exception {
        ScheduledExecutorService writer = Executors.newSingleThreadScheduledExecutor();
        writer.schedule(() -> ring.add(new short[30], 30), 50, TimeUnit.MILLISECONDS);

        assertTrue(ring.await(20, 2000));
        writer.shutdown();
    }

    @Test
    public void givesUpAfterTheTimeout() throws Exception {
        long start = System.nanoTime();
        assertFalse(ring.await(1000, 100));

        long ms = (System.nanoTime() - start) / 1_000_000;
        assertTrue(ms + " ms", ms >= 90 && ms < 1000);
    }

    private static short[] samples(int from, int to) {
        short[] s = new short[to - from];
        for (int i = 0; i < s.length; i++) s[i] = (short) (from + i);
        return s;
    }
}
