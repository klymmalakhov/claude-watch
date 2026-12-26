package dev.klym.watchprobe;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The log and the result of each check. Stored on the phone. */
final class Report {
    static final String VERSION = BuildConfig.VERSION_NAME;
    static final String REDIRECT = "redirect";
    static final String AGAIN = "again";
    static final String ANSWER = "answer";
    static final String START_TALK = "startTalk";
    static final String START_NOTE = "startNote";
    static final String ROUTE = "route";
    static final String MIC = "mic";
    static final String LOCKED = "locked";
    static final String NOTE = "note";
    static final String HANG_UP = "hangup";

    static final String[] KEYS = {REDIRECT, AGAIN, ANSWER, START_TALK, START_NOTE, ROUTE, MIC, LOCKED, NOTE, HANG_UP};
    static final String[] LABELS = {
        "Телефон поймал звонок с часов",
        "Повторный звонок с часов",
        "Часы соединились с приложением",
        "Сигнал «Клод» после набора",
        "Сигнал «Клод Заметка» после набора",
        "Звук держится на часах",
        "Микрофон часов слышит тебя",
        "Работает с заблокированным телефоном",
        "Длинная запись",
        "Сброс на часах завершает звонок",
    };

    private static final String TAG = "WatchProbe";
    private static final String FILE = "log.txt";
    private static final int SHARE_CHARS = 60_000;
    private static final int MAX_BYTES = 100_000;

    private Report() {}

    static synchronized void log(Context c, String line) {
        Log.i(TAG, line);
        String stamp = new SimpleDateFormat("dd.MM HH:mm:ss.SSS", Locale.ROOT).format(new Date());
        File f = new File(c.getFilesDir(), FILE);
        try {
            if (f.length() > MAX_BYTES) {
                String all = read(c);
                try (FileOutputStream out = new FileOutputStream(f)) {
                    out.write(all.substring(all.length() / 2).getBytes(StandardCharsets.UTF_8));
                }
            }
            try (FileOutputStream out = new FileOutputStream(f, true)) {
                out.write((stamp + "  " + line + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            Log.w(TAG, "could not write the log", e);
        }
    }

    static synchronized String read(Context c) {
        File f = new File(c.getFilesDir(), FILE);
        if (!f.exists()) return "";
        try {
            return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    static void result(Context c, String key, boolean ok, String detail) {
        prefs(c).edit().putString(key, (ok ? "1" : "0") + detail).apply();
        log(c, "ИТОГ " + key + ": " + (ok ? "да" : "НЕТ") + ", " + detail);
    }

    /** Counts calls from the watch. A second one proves that the first was closed properly. */
    static void caught(Context c) {
        int n = prefs(c).getInt("caught", 0) + 1;
        prefs(c).edit().putInt("caught", n).apply();
        if (n > 1) result(c, AGAIN, true, "поймано звонков: " + n);
    }

    /** Clears the results of the previous version and keeps the log. */
    static void startVersion(Context c) {
        SharedPreferences p = prefs(c);
        if (VERSION.equals(p.getString("version", null))) return;
        String last = p.getString("lastRecording", null);
        p.edit().clear().putString("version", VERSION).putString("lastRecording", last).apply();
        log(c, "════ версия " + VERSION);
    }

    /** One line per check: "✓ label: detail". */
    static String summary(Context c) {
        SharedPreferences p = prefs(c);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < KEYS.length; i++) {
            String v = p.getString(KEYS[i], null);
            String mark = v == null ? "·" : v.startsWith("1") ? "✓" : "✗";
            b.append(mark).append("  ").append(LABELS[i]);
            b.append(v == null ? ": ещё не проверено" : ": " + v.substring(1)).append('\n');
        }
        return b.toString();
    }

    static String full(Context c) {
        return "Проверка часов " + VERSION + "\n"
            + "Телефон: " + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE
            + " (API " + Build.VERSION.SDK_INT + "), сборка " + Build.DISPLAY + "\n\n"
            + summary(c)
            + "Способ: " + (RingService.ringsBack(c) ? "запасной, перезвон на часы" : "прямой ответ на звонок часов") + "\n"
            + "Сейчас: " + PhoneState.now(c) + "\n\n"
            + tail(read(c), SHARE_CHARS);
    }

    /** The newest part. A longer text does not fit into a share intent. */
    static String tail(String s, int max) {
        return s.length() <= max ? s : "…" + s.substring(s.length() - max);
    }

    static synchronized void clear(Context c) {
        prefs(c).edit().clear().putString("version", VERSION).apply();
        File f = new File(c.getFilesDir(), FILE);
        if (f.exists() && !f.delete()) Log.w(TAG, "could not delete the log");
    }

    static void setLastRecording(Context c, String uri) {
        prefs(c).edit().putString("lastRecording", uri).apply();
    }

    static String lastRecording(Context c) {
        return prefs(c).getString("lastRecording", null);
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("report", Context.MODE_PRIVATE);
    }
}
