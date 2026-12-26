package dev.klym.watchprobe;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class EndpointerTest {
    private static final int LOUD = 5000;
    private static final int QUIET = 100;

    /** 20 ms frames, a pause of 1.5 s ends the phrase, 8 s without speech is silence, 10 s is the limit. */
    private final Endpointer endpointer = new Endpointer(20, 700, 3, 1500, 8000, 10_000);

    @Test
    public void phraseEndsAfterAPause() {
        assertEquals(Endpointer.WAITING, feed(50, QUIET));
        assertEquals(Endpointer.SPEAKING, feed(3, LOUD));
        assertEquals(Endpointer.SPEAKING, feed(74, QUIET));
        assertEquals(Endpointer.DONE, feed(1, QUIET));
        assertEquals("stays done", Endpointer.DONE, feed(1, LOUD));
    }

    @Test
    public void shortPauseDoesNotEndThePhrase() {
        feed(3, LOUD);
        feed(70, QUIET);
        assertEquals(Endpointer.SPEAKING, feed(1, LOUD));
        assertEquals(Endpointer.SPEAKING, feed(74, QUIET));
        assertEquals(Endpointer.DONE, feed(1, QUIET));
    }

    @Test
    public void clickIsNotSpeech() {
        feed(2, LOUD);
        assertEquals(Endpointer.SILENT, feed(398, QUIET));
    }

    @Test
    public void speechWithoutPausesStopsAtTheLimit() {
        assertEquals(Endpointer.FULL, feed(500, LOUD));
    }

    private int feed(int frames, int peak) {
        for (int i = 0; i < frames; i++) endpointer.frame(peak);
        return endpointer.state();
    }
}
