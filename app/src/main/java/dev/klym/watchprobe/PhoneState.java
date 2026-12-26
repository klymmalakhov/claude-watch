package dev.klym.watchprobe;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.List;

/**
 * Call state as the phone sees it, for the report. If the watch says "a call is already
 * in progress" and nothing is open here, the stale call is on the watch side. Device
 * names and addresses are not logged.
 */
final class PhoneState {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile BluetoothHeadset headset;

    private PhoneState() {}

    /** Connects to the headset profile. Without the Bluetooth permission only audio state is reported. */
    static void watch(Context c) {
        if (headset != null || !mayAsk(c)) return;
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) return;
        adapter.getProfileProxy(c.getApplicationContext(), new BluetoothProfile.ServiceListener() {
            @Override
            public void onServiceConnected(int profile, BluetoothProfile proxy) {
                headset = (BluetoothHeadset) proxy;
            }

            @Override
            public void onServiceDisconnected(int profile) {
                headset = null;
            }
        }, BluetoothProfile.HEADSET);
    }

    static void logAfterCall(final Context c) {
        for (final int s : new int[] {1, 4}) {
            MAIN.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (WatchCall.current == null) Report.log(c, "через " + s + " с после звонка: " + now(c));
                }
            }, s * 1000L);
        }
    }

    @SuppressWarnings("MissingPermission") // Checked in mayAsk.
    static String now(Context c) {
        AudioManager audio = c.getSystemService(AudioManager.class);
        StringBuilder b = new StringBuilder("звук ").append(modeName(audio.getMode()));
        if (Build.VERSION.SDK_INT >= 31) {
            AudioDeviceInfo d = audio.getCommunicationDevice();
            b.append(", устройство для разговора: ").append(d == null ? "нет" : "тип " + d.getType());
        }
        BluetoothHeadset h = headset;
        if (h == null || !mayAsk(c)) return b.append(", Bluetooth не проверен").toString();
        try {
            List<BluetoothDevice> on = h.getConnectedDevices();
            int open = 0;
            for (BluetoothDevice d : on) {
                if (h.isAudioConnected(d)) open++;
            }
            b.append(", для звонков по Bluetooth подключено: ").append(on.size()).append(", голосовой канал ").append(open > 0 ? "ОТКРЫТ" : "закрыт");
        } catch (RuntimeException e) {
            b.append(", Bluetooth: ").append(e);
        }
        return b.toString();
    }

    private static boolean mayAsk(Context c) {
        return Build.VERSION.SDK_INT < 31
            || c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    static String modeName(int mode) {
        switch (mode) {
            case AudioManager.MODE_NORMAL: return "обычный (звонка нет)";
            case AudioManager.MODE_RINGTONE: return "вызов";
            case AudioManager.MODE_IN_CALL: return "телефонный разговор";
            case AudioManager.MODE_IN_COMMUNICATION: return "разговор через приложение";
            default: return "режим " + mode;
        }
    }
}
