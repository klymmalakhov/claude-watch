package dev.klym.watchprobe;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** A mistake here would break real calls, emergency ones included. */
public class WatchContactsTest {
    @Test
    public void recognisesItsTwoNumbersInAnyFormat() {
        assertEquals(WatchContacts.TALK, WatchContacts.modeFor("+21400000000"));
        assertEquals(WatchContacts.TALK, WatchContacts.modeFor("+214 0000 0000"));
        assertEquals(WatchContacts.TALK, WatchContacts.modeFor(" +214-000-000-00 "));
        assertEquals(WatchContacts.TALK, WatchContacts.modeFor("0021400000000"));
        assertEquals(WatchContacts.NOTE, WatchContacts.modeFor("+21400000001"));
        assertEquals(WatchContacts.NOTE, WatchContacts.modeFor("0011 214 00000001"));
    }

    @Test
    public void ignoresEveryOtherNumber() {
        String[] numbers = {
            "000", "112", "911", "106", "101", "102", "103",
            "+61412345678", "0412 345 678", "131450", "1300 000 000", "+380441234567",
            "+21400000002", "+2140000000", "+214000000001", "21400000000", "000021400000000",
            "0", "00", "0011", "+", "", null, "*100#", "#31#", "Клод", "+٢١٤",
        };
        for (String n : numbers) assertEquals("number " + n, WatchContacts.NONE, WatchContacts.modeFor(n));
    }

    @Test
    public void numberAndModeMatch() {
        for (int mode : new int[] {WatchContacts.TALK, WatchContacts.NOTE}) {
            assertEquals(mode, WatchContacts.modeFor(WatchContacts.numberFor(mode)));
        }
    }
}
