package dev.klym.watchprobe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;

import java.util.Collections;

/** Foreground service that keeps the microphone during a call. As a fallback it also rings the watch back. */
public final class RingService extends Service {
    static final String EXTRA_MODE = "dev.klym.watchprobe.MODE";
    static final String EXTRA_WATCH = "dev.klym.watchprobe.WATCH";
    private static final String ACTION_RING = "dev.klym.watchprobe.RING";
    private static final String ACTION_HOLD = "dev.klym.watchprobe.HOLD";
    private static final String ACTION_HANG_UP = "dev.klym.watchprobe.HANG_UP";
    private static final String CALL_CHANNEL = "call";
    private static final String RESULT_CHANNEL = "result";
    private static final int CALL_ID = 1;
    private static final int RESULT_ID = 2;
    /**
     * Telecom unbinds its Bluetooth service 2 s after a call ends. If a new call starts
     * within those 2 s, the watch may never hear that it ended, so wait longer.
     */
    private static final long RING_DELAY_MS = 3000;
    private static final int RING_TRIES = 6;
    /** If Telecom does not deliver the redirected call in this time, ring back instead. */
    private static final long EXPECT_MS = 4000;
    private static final long DEDUP_MS = 10_000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static long askedAt;
    private static volatile boolean running;

    /** The "call the watch" button on the main screen. */
    static void ringNow(Context c, int mode) {
        c.startForegroundService(new Intent(c, RingService.class).setAction(ACTION_RING).putExtra(EXTRA_MODE, mode));
    }

    /** Starts the service for a call that is about to begin or has just been answered. */
    static void hold(Context c, int mode) {
        if (running) return;
        try {
            c.startForegroundService(new Intent(c, RingService.class).setAction(ACTION_HOLD).putExtra(EXTRA_MODE, mode));
        } catch (RuntimeException e) {
            Report.log(c, "система не дала запустить службу микрофона в фоне: " + e);
        }
    }

    /** Fallback mode, a checkbox on the main screen. */
    static boolean ringsBack(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("ringBack", false);
    }

    static void setRingsBack(Context c, boolean on) {
        c.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("ringBack", on).apply();
    }

    /** Rings back if Telecom never delivers the redirected call. */
    static void expectCall(final Context c, final int mode) {
        final long dialled = RedirectService.dialledAt;
        MAIN.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (WatchCall.createdAt >= dialled) return;
                Report.log(c, "Android не отдал звонок приложению за " + EXPECT_MS / 1000 + " с, перезваниваю на часы");
                ringSoon(c, mode, true);
            }
        }, EXPECT_MS);
    }

    static void stop(Context c) {
        // Reset it even if the service never ran, or the next call looks like a duplicate.
        synchronized (RingService.class) {
            askedAt = 0;
        }
        c.stopService(new Intent(c, RingService.class));
    }

    /** Rings once per dial, after the cancelled call is gone. */
    static synchronized void ringSoon(final Context c, final int mode, final boolean fromWatch) {
        long now = SystemClock.elapsedRealtime();
        if (WatchCall.current != null || (askedAt != 0 && now - askedAt < DEDUP_MS)) {
            Report.log(c, "обратный звонок уже идёт");
            return;
        }
        askedAt = now;
        MAIN.postDelayed(new Runnable() {
            @Override
            public void run() {
                ring(c, mode, fromWatch, 1);
            }
        }, fromWatch ? RING_DELAY_MS : 0);
    }

    private static void ring(final Context c, final int mode, final boolean fromWatch, final int attempt) {
        if (WatchCall.current != null) return;
        TelecomManager telecom = c.getSystemService(TelecomManager.class);
        try {
            PhoneAccountHandle account = account(c, telecom);
            if (!telecom.isIncomingCallPermitted(account)) {
                Report.log(c, "попытка " + attempt + ": телефон ещё занят предыдущим звонком");
                if (attempt < RING_TRIES) {
                    MAIN.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            ring(c, mode, fromWatch, attempt + 1);
                        }
                    }, 1000);
                } else {
                    giveUp(c, "телефон не разрешил обратный звонок");
                }
                return;
            }
            Bundle ours = new Bundle();
            ours.putInt(EXTRA_MODE, mode);
            ours.putBoolean(EXTRA_WATCH, fromWatch);
            // Telecom passes these nested. The flat copy is for phones that do not.
            Bundle extras = new Bundle(ours);
            extras.putBundle(TelecomManager.EXTRA_INCOMING_CALL_EXTRAS, ours);
            telecom.addNewIncomingCall(account, extras);
            Report.log(c, "попытка " + attempt + ": звоню на часы");
        } catch (RuntimeException e) {
            giveUp(c, "Android отказал в звонке: " + e);
        }
    }

    static void giveUp(Context c, String why) {
        Report.result(c, Report.ANSWER, false, why);
        stop(c);
    }

    static PhoneAccountHandle account(Context c) {
        return account(c, c.getSystemService(TelecomManager.class));
    }

    private static PhoneAccountHandle account(Context c, TelecomManager telecom) {
        PhoneAccountHandle h = new PhoneAccountHandle(new ComponentName(c, WatchConnectionService.class), "watch-probe");
        Bundle extras = new Bundle();
        // Makes the call visible to Bluetooth and so to the watch.
        extras.putBoolean(PhoneAccount.EXTRA_ADD_SELF_MANAGED_CALLS_TO_INCALLSERVICE, true);
        telecom.registerPhoneAccount(PhoneAccount.builder(h, WatchContacts.TALK_NAME)
            .setCapabilities(PhoneAccount.CAPABILITY_SELF_MANAGED)
            .setSupportedUriSchemes(Collections.singletonList(PhoneAccount.SCHEME_TEL))
            .setExtras(extras)
            .build());
        return h;
    }

    // --- Notifications ---

    /** A regular notification, so Mi Fitness can forward it to the watch. */
    static void notifyResult(Context c, String text) {
        NotificationManager nm = channels(c);
        nm.notify(RESULT_ID, new Notification.Builder(c, RESULT_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(WatchContacts.TALK_NAME)
            .setContentText(text)
            .setStyle(new Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp(c))
            .setAutoCancel(true)
            .build());
    }

    private static NotificationManager channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CALL_CHANNEL, "Идёт звонок", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(RESULT_CHANNEL, "Ответы и заметки", NotificationManager.IMPORTANCE_HIGH));
        return nm;
    }

    private static PendingIntent openApp(Context c) {
        return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification callNotification() {
        channels(this);
        PendingIntent hangUp = PendingIntent.getService(this, 1,
            new Intent(this, RingService.class).setAction(ACTION_HANG_UP),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CALL_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_phone_call)
            .setContentTitle("Проверка часов")
            .setContentText("Идёт разговор с часами")
            .setContentIntent(openApp(this))
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_CALL)
            .addAction(new Notification.Action.Builder(null, "Сбросить", hangUp).build())
            .build();
    }

    // --- Service ---

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_HANG_UP.equals(action)) {
            WatchCall call = WatchCall.current;
            if (call != null) call.end(DisconnectCause.LOCAL, "кнопка «Сбросить» на телефоне");
            else stopSelf();
            return START_NOT_STICKY;
        }
        running = foreground();
        if (!running) Report.log(this, "служба микрофона не получила права работать в фоне");
        if (ACTION_RING.equals(action)) {
            ringSoon(getApplicationContext(), intent.getIntExtra(EXTRA_MODE, WatchContacts.TALK), false);
        } else if (!ACTION_HOLD.equals(action)) {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    /** Tries "call + microphone", then each type alone if the phone refuses. */
    private boolean foreground() {
        Notification n = callNotification();
        if (Build.VERSION.SDK_INT < 30) {
            startForeground(CALL_ID, n);
            return true;
        }
        int call = ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL;
        int mic = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
        int[] types = {call | mic, mic, call};
        String[] names = {"звонок и микрофон", "микрофон", "только звонок, микрофона нет"};
        for (int i = 0; i < types.length; i++) {
            try {
                startForeground(CALL_ID, n, types[i]);
                Report.log(this, "служба работает: " + names[i]);
                return true;
            } catch (RuntimeException e) {
                Report.log(this, "тип службы «" + names[i] + "» отклонён: " + e.getMessage());
            }
        }
        return false;
    }

    @Override
    public void onDestroy() {
        synchronized (RingService.class) {
            askedAt = 0;
        }
        running = false;
        MAIN.removeCallbacksAndMessages(null);
        WatchCall call = WatchCall.current;
        if (call != null) call.end(DisconnectCause.LOCAL, "служба остановлена");
        super.onDestroy();
    }
}
