package dev.klym.watchprobe;

import android.app.KeyguardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.telecom.DisconnectCause;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * The conversation inside one call, on its own thread. The microphone stays open, so
 * words said right after the app stops talking are kept, even if they come before the beep.
 */
final class Session implements Runnable {
    static final int RATE = 16000;
    private static final int FRAME = RATE / 50;
    private static final int PHRASE_MS = 60_000;
    private static final int PHRASES = 3;
    private static final long NOTE_S = 10 * 60;
    /** Peaks above this count as speech. */
    private static final int VOICE_PEAK = 700;
    private static final int SIGNAL_MS = 350;
    /** How late the app's own sound may come back through the watch. */
    private static final int ECHO_MS = 300;
    /** TTS audio ends with a short silence, and by then a fast speaker is already talking. */
    private static final int EARLY_MS = 300;

    private static final class Stopped extends Exception {}

    private final Context c;
    private final WatchCall call;
    private final AudioManager audio;
    private final AudioAttributes voice = new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build();

    private volatile boolean stopped;
    private Microphone mic;
    /** The "your turn" beep. */
    private AudioTrack signal;

    private volatile TextToSpeech tts;
    private final CountDownLatch voiceReady = new CountDownLatch(1);
    private volatile int voiceStatus = TextToSpeech.ERROR;

    /** Microphone result of every phrase in this call. */
    private final StringBuilder takes = new StringBuilder();
    private int tries;
    private int good;
    private int ownVoice;

    Session(Context c, WatchCall call) {
        this.c = c;
        this.call = call;
        this.audio = c.getSystemService(AudioManager.class);
    }

    void start() {
        new Thread(this, "watch-probe").start();
    }

    /** The call is over. May be called from any thread. */
    void stop() {
        stopped = true;
        TextToSpeech t = tts;
        if (t != null) {
            try {
                t.stop();
            } catch (RuntimeException ignored) {
                // TTS is already gone.
            }
        }
    }

    @Override
    public void run() {
        try {
            boolean locked = c.getSystemService(KeyguardManager.class).isKeyguardLocked();
            Report.result(c, Report.LOCKED, locked, locked ? "телефон был заблокирован" : "телефон был разблокирован, повтори с заблокированным");
            // TTS takes seconds to start, and a note does not need it.
            if (call.mode != WatchContacts.NOTE) startVoice();
            Thread.sleep(600);
            boolean watch = call.routeToWatch(audio);
            Report.log(c, "звук на часах: " + (watch ? "да" : "НЕТ, разговор идёт через телефон") + ", " + PhoneState.modeName(audio.getMode()));
            mic = new Microphone(openMicrophone());
            if (call.mode == WatchContacts.NOTE) note();
            else talk();
        } catch (Stopped e) {
            Report.log(c, "разговор прерван сбросом");
        } catch (Exception e) {
            Report.log(c, "ошибка во время звонка: " + Log.getStackTraceString(e));
        } finally {
            if (mic != null) mic.close();
            if (signal != null) signal.release();
            TextToSpeech t = tts;
            if (t != null) t.shutdown();
            call.end(DisconnectCause.LOCAL, "проверка закончилась");
            RingService.stop(c);
        }
    }

    private void check() throws Stopped {
        if (stopped) throw new Stopped();
    }

    // --- TALK: echo test ---

    private void talk() throws Exception {
        waitForVoice();
        long from = say("Скажи фразу после сигнала, я повторю.");
        int heard = 0;
        int silent = 0;
        while (heard < PHRASES && silent < 2) {
            check();
            Take take = listen(from);
            check();
            if (take == null) {
                silent++;
                if (silent < 2) from = say("Ничего не слышу. Скажи ещё раз после сигнала.");
                continue;
            }
            silent = 0;
            heard++;
            from = play(Wav.louder(take.pcm, take.pcm.length, 16000, 8));
            // The microphone keeps recording while the file is written.
            save("fraza-" + stamp() + ".wav", Wav.bytes(take.pcm, take.pcm.length));
        }
        say(heard > 0 ? "Проверка закончена." : "Микрофон часов молчит.");
        Report.log(c, "голос приложения в микрофоне часов: громкость до " + ownVoice + " из 32767");
        // Shows where the watch cuts a notification.
        RingService.notifyResult(c, NotificationRuler.text(300, 20));
    }

    private static final class Take {
        final short[] pcm;

        Take(short[] pcm) {
            this.pcm = pcm;
        }
    }

    /**
     * One phrase, up to a 1.5 s pause. It starts at sample "from", where the app stopped
     * talking, not at the beep. Null if nothing was said.
     */
    private Take listen(long from) throws Exception {
        call.waitForWatch();
        signal();
        // Skip the beep and its echo when looking for speech.
        long start = mic.now() + samples(SIGNAL_MS + ECHO_MS);
        long at = start;
        Endpointer ep = new Endpointer(1000 * FRAME / RATE, VOICE_PEAK, 3, 1500, 8000, PHRASE_MS);
        while (!stopped) {
            if (!mic.await(at + FRAME)) {
                Report.log(c, "микрофон перестал отдавать звук, код " + mic.error());
                break;
            }
            int s = ep.frame(mic.peak(at, at + FRAME));
            at += FRAME;
            if (s != Endpointer.WAITING && s != Endpointer.SPEAKING) break;
        }
        boolean heard = ep.state() == Endpointer.DONE || ep.state() == Endpointer.FULL || ep.state() == Endpointer.SPEAKING;
        reportMicrophone(mic.device(), mic.copy(start, at));
        Report.log(c, "до сигнала и во время него: громкость " + mic.peak(from, start) + " из 32767");
        return heard ? new Take(mic.copy(from, at)) : null;
    }

    private void reportMicrophone(AudioDeviceInfo from, short[] pcm) {
        int peak = 0;
        double energy = 0;
        for (short v : pcm) {
            peak = Math.max(peak, Math.abs((int) v));
            energy += (double) v * v;
        }
        // Noise can peak as high as a quiet voice, so log the RMS too.
        reportMicrophone(from, peak, String.format(Locale.ROOT, "%.1f с, в среднем %d",
            pcm.length / (double) RATE, Math.round(Math.sqrt(energy / Math.max(1, pcm.length)))));
    }

    private void reportMicrophone(AudioDeviceInfo from, int peak, String length) {
        int type = from == null ? -1 : from.getType();
        // 26 is TYPE_BLE_HEADSET (Android 12+).
        boolean watchMic = type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || type == 26;
        String detail = (watchMic ? "микрофон часов" : "микрофон телефона, тип " + type)
            + ", громкость " + peak + " из 32767, " + length;
        if (peak == 0) detail += ". Полная тишина: Android не дал микрофон в фоне";
        tries++;
        if (watchMic && peak > VOICE_PEAK) good++;
        takes.append("; ").append(tries).append(") ").append(detail);
        Report.result(c, Report.MIC, good > 0, "речь слышна " + good + " из " + tries + takes);
    }

    // --- NOTE: one recording until the hang-up ---

    private void note() throws Exception {
        long at = mic.now();
        signal();
        File file = new File(c.getFilesDir(), "note.wav");
        long bytes = 0;
        int loudest = 0;
        AudioDeviceInfo from = null;
        try (RandomAccessFile out = new RandomAccessFile(file, "rw")) {
            out.setLength(0);
            out.write(Wav.header(0, RATE));
            int chunk = RATE / 10;
            int part = 0;
            int chunks = 0;
            while (!stopped && bytes < NOTE_S * RATE * 2) {
                if (!mic.await(at + chunk)) {
                    if (!stopped) Report.log(c, "микрофон перестал отдавать звук, код " + mic.error());
                    break;
                }
                byte[] pcm = Wav.bytes(mic.copy(at, at + chunk), chunk);
                at += chunk;
                out.write(pcm);
                bytes += pcm.length;
                part = Math.max(part, Wav.peak(pcm, pcm.length));
                from = mic.device();
                if (++chunks % 100 == 0) {
                    loudest = Math.max(loudest, part);
                    Report.log(c, "запись " + bytes / (RATE * 2) + " с, громкость " + part
                        + ", источник " + (from == null ? "?" : String.valueOf(from.getType())));
                    part = 0;
                }
            }
            loudest = Math.max(loudest, part);
            out.seek(0);
            out.write(Wav.header(bytes, RATE));
        }
        long seconds = bytes / (RATE * 2);
        String length = seconds / 60 + " мин " + seconds % 60 + " с";
        reportMicrophone(from, loudest, length);
        saveFile("zametka-" + stamp() + ".wav", file);
        Report.result(c, Report.NOTE, seconds > 0 && loudest > VOICE_PEAK, length + ", файл в Загрузках, папка WatchProbe");
        RingService.notifyResult(c, "Заметка записана: " + length);
    }

    // --- Audio ---

    private static long samples(int ms) {
        return RATE / 1000L * ms;
    }

    @SuppressWarnings("MissingPermission")
    private AudioRecord openMicrophone() {
        int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, RATE * 2));
        if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
            rec.release();
            throw new IllegalStateException("микрофон не открылся, проверь разрешение");
        }
        if (call.onWatchNow()) {
            for (AudioDeviceInfo d : audio.getDevices(AudioManager.GET_DEVICES_INPUTS)) {
                if (d.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
                    rec.setPreferredDevice(d);
                    break;
                }
            }
        }
        return rec;
    }

    private static AudioFormat outFormat() {
        return new AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build();
    }

    /**
     * Plays the beep and does not wait for it. It has to be a static track: a streaming one
     * starts only when its buffer is full, and the beep is shorter than the buffer. In 0.1.1
     * the beep was never heard, and waiting for it cost 3 s of speech.
     */
    private void signal() {
        if (signal == null) {
            short[] tone = Wav.tone(RATE, 880, SIGNAL_MS);
            signal = new AudioTrack.Builder()
                .setAudioAttributes(voice)
                .setAudioFormat(outFormat())
                .setBufferSizeInBytes(tone.length * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build();
            signal.write(tone, 0, tone.length);
            long dialled = RedirectService.dialledAt;
            if (call.fromWatch && dialled > 0) {
                double s = (SystemClock.elapsedRealtime() - dialled) / 1000.0;
                double limit = call.mode == WatchContacts.NOTE ? 3 : 8;
                Report.result(c, call.mode == WatchContacts.NOTE ? Report.START_NOTE : Report.START_TALK, s <= limit,
                    String.format(Locale.ROOT, "через %.1f с, цель %.0f с", s, limit));
            }
        } else {
            signal.stop();
            signal.reloadStaticData();
        }
        signal.play();
    }

    /** Plays the samples. Returns the position in the recording where playback ended. */
    private long play(short[] pcm) throws InterruptedException {
        int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack track = new AudioTrack.Builder()
            .setAudioAttributes(voice)
            .setAudioFormat(outFormat())
            .setBufferSizeInBytes(Math.max(min, RATE))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build();
        long began = mic.now();
        try {
            // A streaming track starts only when its buffer is full, so pad a short sound with silence.
            short[] all = pcm.length < track.getBufferSizeInFrames() ? Arrays.copyOf(pcm, track.getBufferSizeInFrames()) : pcm;
            track.play();
            int at = 0;
            while (at < all.length && !stopped) {
                int put = track.write(all, at, Math.min(FRAME * 5, all.length - at));
                if (put <= 0) break;
                at += put;
            }
            long until = SystemClock.elapsedRealtime() + 3000;
            while (!stopped && track.getPlaybackHeadPosition() < Math.min(at, pcm.length) && SystemClock.elapsedRealtime() < until) Thread.sleep(20);
            track.stop();
        } finally {
            track.release();
        }
        long done = mic.now();
        ownVoice = Math.max(ownVoice, mic.peak(began, done));
        return done;
    }

    /** Does not wait: TTS takes a second or more to start. */
    private void startVoice() {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                tts = new TextToSpeech(c, new TextToSpeech.OnInitListener() {
                    @Override
                    public void onInit(int s) {
                        voiceStatus = s;
                        voiceReady.countDown();
                    }
                });
            }
        });
    }

    private void waitForVoice() throws InterruptedException {
        if (!voiceReady.await(8, TimeUnit.SECONDS) || voiceStatus != TextToSpeech.SUCCESS) {
            Report.log(c, "голос телефона не запустился, будут только сигналы");
            TextToSpeech t = tts;
            tts = null;
            if (t != null) t.shutdown();
            return;
        }
        int lang = tts.setLanguage(new Locale("ru", "RU"));
        if (lang < TextToSpeech.LANG_AVAILABLE) Report.log(c, "русского голоса в телефоне нет, код " + lang);
        tts.setAudioAttributes(voice);
    }

    /** Speaks the text. Returns the position in the recording where the voice ended. */
    private long say(String text) throws Exception {
        check();
        TextToSpeech t = tts;
        if (t == null) return mic.now();
        final CountDownLatch done = new CountDownLatch(1);
        t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String id) {}

            @Override
            public void onDone(String id) {
                done.countDown();
            }

            @Override
            @SuppressWarnings("deprecation")
            public void onError(String id) {
                done.countDown();
            }

            @Override
            public void onError(String id, int code) {
                Report.log(c, "голос телефона: ошибка " + code);
                done.countDown();
            }

            @Override
            public void onStop(String id, boolean interrupted) {
                done.countDown();
            }
        });
        long began = mic.now();
        if (t.speak(text, TextToSpeech.QUEUE_FLUSH, new Bundle(), "say") != TextToSpeech.SUCCESS) return mic.now();
        for (int i = 0; i < 200 && !stopped; i++) {
            if (done.await(100, TimeUnit.MILLISECONDS)) break;
        }
        check();
        long end = mic.now();
        ownVoice = Math.max(ownVoice, mic.peak(began, end));
        return Math.max(began, end - samples(EARLY_MS));
    }

    // --- Files in Downloads/WatchProbe. No storage permission is needed on Android 10+ ---

    private static String stamp() {
        return new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date());
    }

    private void save(String name, byte[] pcm) {
        try (OutputStream out = newDownload(name)) {
            out.write(Wav.header(pcm.length, RATE));
            out.write(pcm);
        } catch (IOException | RuntimeException e) {
            Report.log(c, "не удалось сохранить " + name + ": " + e);
        }
    }

    private void saveFile(String name, File from) {
        try (InputStream in = new FileInputStream(from); OutputStream out = newDownload(name)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } catch (IOException | RuntimeException e) {
            Report.log(c, "не удалось сохранить " + name + ": " + e);
        }
    }

    private OutputStream newDownload(String name) throws IOException {
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "audio/x-wav");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/WatchProbe");
        ContentResolver r = c.getContentResolver();
        Uri uri = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        OutputStream out = uri == null ? null : r.openOutputStream(uri);
        if (out == null) throw new IOException("нет доступа к Загрузкам");
        Report.setLastRecording(c, uri.toString());
        return out;
    }
}
