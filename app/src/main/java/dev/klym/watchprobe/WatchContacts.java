package dev.klym.watchprobe;

/**
 * The two contacts the watch calls. +214 is an unassigned country code: if a call
 * ever gets past the app, the network can only reject it.
 */
final class WatchContacts {
    static final int NONE = 0;
    /** Echo test: say a phrase, hear it back. */
    static final int TALK = 1;
    /** One recording until the hang-up. */
    static final int NOTE = 2;

    static final String TALK_NUMBER = "+21400000000";
    static final String NOTE_NUMBER = "+21400000001";
    static final String TALK_NAME = "Клод";
    static final String NOTE_NAME = "Клод Заметка";

    private WatchContacts() {}

    /** Digits with a leading "+". The dialling prefixes 0011 (Australia) and 00 become "+". */
    static String normalise(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        StringBuilder d = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= '0' && c <= '9') d.append(c);
        }
        String digits = d.toString();
        if (t.startsWith("+")) return "+" + digits;
        if (digits.startsWith("0011")) return "+" + digits.substring(4);
        if (digits.startsWith("00")) return "+" + digits.substring(2);
        return digits;
    }

    /** TALK or NOTE for the app's own numbers, NONE for any other. */
    static int modeFor(String dialled) {
        String n = normalise(dialled);
        if (TALK_NUMBER.equals(n)) return TALK;
        if (NOTE_NUMBER.equals(n)) return NOTE;
        return NONE;
    }

    static String numberFor(int mode) {
        return mode == NOTE ? NOTE_NUMBER : TALK_NUMBER;
    }

    static String nameFor(int mode) {
        return mode == NOTE ? NOTE_NAME : TALK_NAME;
    }
}
