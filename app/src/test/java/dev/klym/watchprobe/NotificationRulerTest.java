package dev.klym.watchprobe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NotificationRulerTest {
    @Test
    public void everyMarkEndsAtItsOwnCharacter() {
        String text = NotificationRuler.text(300, 20);

        assertEquals(300, text.length());
        for (int mark = 20; mark <= 300; mark += 20) {
            assertTrue("mark " + mark, text.substring(0, mark).endsWith("[" + mark + "]"));
        }
    }
}
