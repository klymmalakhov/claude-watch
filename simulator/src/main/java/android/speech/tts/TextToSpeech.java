package android.speech.tts;

import android.content.Context;
import android.media.AudioAttributes;
import android.os.Bundle;

import java.util.Locale;

import sim.Room;
import sim.Sim;

/** Takes a second to start and 60 ms per character to speak. */
public class TextToSpeech {
    public static final int SUCCESS = 0;
    public static final int ERROR = -1;
    public static final int LANG_AVAILABLE = 0;
    public static final int QUEUE_FLUSH = 0;

    private volatile UtteranceProgressListener listener;
    private volatile boolean stopped;

    public interface OnInitListener {
        void onInit(int status);
    }

    public TextToSpeech(Context context, OnInitListener onInit) {
        if (Sim.ttsWorks) Sim.post(1000 / Room.speed, () -> onInit.onInit(SUCCESS));
        else onInit.onInit(ERROR);
    }

    public int setLanguage(Locale locale) {
        return LANG_AVAILABLE;
    }

    public int setAudioAttributes(AudioAttributes attributes) {
        return SUCCESS;
    }

    public int setOnUtteranceProgressListener(UtteranceProgressListener listener) {
        this.listener = listener;
        return SUCCESS;
    }

    public int speak(CharSequence text, int queueMode, Bundle params, String id) {
        Sim.log("say " + text);
        stopped = false;
        UtteranceProgressListener to = listener;
        long from = Room.clock();
        long end = from + 60L * text.length();
        Room.Sound sound = Room.appSound(from, end);
        new Thread(() -> {
            while (Room.clock() < end && !stopped) Room.waitUntil(Room.clock() + 20);
            if (stopped) {
                sound.endAt(Room.clock());
                to.onStop(id, true);
                return;
            }
            if (!isGoodbye(text.toString())) Room.voiceEnded(end);
            to.onDone(id);
        }, "tts").start();
        return SUCCESS;
    }

    /** Nobody answers the last sentence of a call. */
    private static boolean isGoodbye(String text) {
        return text.contains("закончена") || text.contains("молчит");
    }

    public int stop() {
        stopped = true;
        return SUCCESS;
    }

    public void shutdown() {
        Sim.log("tts shutdown");
    }
}
