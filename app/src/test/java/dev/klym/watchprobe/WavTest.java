package dev.klym.watchprobe;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class WavTest {
    @Test
    public void headerOfATenMinuteFile() {
        long data = 16_000L * 2 * 600;
        ByteBuffer header = ByteBuffer.wrap(Wav.header(data, 16_000)).order(ByteOrder.LITTLE_ENDIAN);

        assertEquals(44, header.capacity());
        assertEquals("RIFF", 0x46464952, header.getInt(0));
        assertEquals("file size", 36 + data, header.getInt(4));
        assertEquals("channels", 1, header.getShort(22));
        assertEquals("sample rate", 16_000, header.getInt(24));
        assertEquals("byte rate", 32_000, header.getInt(28));
        assertEquals("bits per sample", 16, header.getShort(34));
        assertEquals("data size", data, header.getInt(40));
    }

    @Test
    public void samplesToBytesAndPeak() {
        short[] pcm = {0, 1, -1, 1234, -32768, 32767, -300};
        byte[] bytes = Wav.bytes(pcm, pcm.length);

        ByteBuffer in = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        for (short v : pcm) assertEquals(v, in.getShort());
        assertEquals(32768, Wav.peak(bytes, bytes.length));
        assertEquals("first four samples", 1234, Wav.peak(bytes, 8));
    }

    @Test
    public void louderNeverClips() {
        assertArrayEquals(new short[] {800, -800}, Wav.louder(new short[] {100, -100}, 2, 16_000, 8));
        assertArrayEquals(new short[] {30_000, -30_000}, Wav.louder(new short[] {30_000, -30_000}, 2, 16_000, 8));
        assertArrayEquals(new short[] {0, 0}, Wav.louder(new short[] {0, 0}, 2, 16_000, 8));
    }

    /** The first beep was 35 ms long and nobody could hear it on the watch. */
    @Test
    public void beepIsLongAndLoudWithSoftEdges() {
        short[] tone = Wav.tone(16_000, 880, 350);

        assertEquals(5600, tone.length);
        assertEquals(0, tone[0]);
        assertEquals(0, tone[tone.length - 1]);
        int peak = 0;
        int loud = 0;
        for (short v : tone) {
            peak = Math.max(peak, Math.abs((int) v));
            if (Math.abs((int) v) > 3000) loud++;
        }
        assertTrue("peak " + peak, peak > 11_000 && peak <= 12_000);
        assertTrue("loud samples " + loud, loud > tone.length * 3 / 4);
    }
}
