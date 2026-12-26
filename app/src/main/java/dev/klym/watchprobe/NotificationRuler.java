package dev.klym.watchprobe;

/** Test text for a notification, to see how many characters fit on the watch. */
final class NotificationRuler {
    private NotificationRuler() {}

    /** Filler with marks: "[120]" ends exactly at character 120. */
    static String text(int length, int step) {
        String filler = "проверка текста на часах ";
        StringBuilder b = new StringBuilder();
        int f = 0;
        for (int mark = step; mark <= length; mark += step) {
            String label = "[" + mark + "]";
            while (b.length() < mark - label.length()) b.append(filler.charAt(f++ % filler.length()));
            b.append(label);
        }
        return b.toString();
    }
}
