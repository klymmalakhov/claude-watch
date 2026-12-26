package dev.klym.watchprobe;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Setup, results and report on one screen. */
public final class MainActivity extends Activity {
    private static final int ASK_PERMISSIONS = 1;
    private static final int ASK_ROLE = 2;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            render();
            main.postDelayed(this, 1000);
        }
    };

    private Button permissions;
    private Button role;
    private TextView hint;
    private TextView summary;
    private TextView log;
    private String shownLog = "";

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        box.setPadding(pad, pad, pad, pad);

        text(box, "Версия " + Report.VERSION + ". Часы звонят контакту «Клод», и на этот звонок отвечает приложение. В сеть он не уходит. "
            + "Так проверяем звук и микрофон часов. Доступа в интернет у приложения нет.", 16, false);

        text(box, "Подготовка", 20, true);
        permissions = button(box, "", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askPermissions();
            }
        });
        role = button(box, "", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askRole();
            }
        });
        button(box, "3. Создать контакт «Клод»", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addContact(WatchContacts.TALK_NAME, WatchContacts.TALK_NUMBER);
            }
        });
        button(box, "4. Создать контакт «Клод Заметка»", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addContact(WatchContacts.NOTE_NAME, WatchContacts.NOTE_NUMBER);
            }
        });
        text(box, "5. В Mi Fitness открой устройство, раздел приложений, «Избранные контакты» (Favorite contacts) и добавь оба контакта. "
            + "Bluetooth-звонки на часах должны быть включены. Если такого раздела нет, набери на часах 0021400000000 для «Клод» "
            + "или 0021400000001 для «Клод Заметка».", 16, false);
        hint = text(box, "", 16, false);

        text(box, "Проверка", 20, true);
        text(box, "Если часы пишут, что звонок уже идёт, выключи Bluetooth на телефоне, подожди 10 секунд, включи и дождись подключения часов.\n\n"
            + "1. Заблокируй телефон и убери в карман. Из списка недавних приложение не смахивай.\n"
            + "2. На часах позвони контакту «Клод». Часы соединятся сами, второго звонка не будет. "
            + "Скажи фразу после сигнала и послушай повтор, и так три раза. Слова, сказанные раньше сигнала, тоже сохраняются.\n"
            + "3. Подожди 5 секунд и позвони «Клод» ещё раз. Должно сработать так же.\n"
            + "4. Позвони контакту «Клод Заметка». Подсказки не будет: после сигнала сразу говори, в конце сбрось звонок на часах.\n"
            + "5. Посмотри на часах уведомление от «Клод»: до какого числа в скобках виден текст.", 16, false);
        button(box, "Позвонить на часы с телефона", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    toast("Сначала дай разрешения, шаг 1");
                    return;
                }
                RingService.ringNow(MainActivity.this, WatchContacts.TALK);
            }
        });
        CheckBox spare = new CheckBox(this);
        spare.setText("Запасной способ: отменить звонок часов и перезвонить на них. Включай, только если обычный не соединяет.");
        spare.setTextSize(16);
        spare.setMinHeight(dp(48));
        spare.setChecked(RingService.ringsBack(this));
        spare.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean on) {
                RingService.setRingsBack(MainActivity.this, on);
            }
        });
        box.addView(spare);

        text(box, "Итог", 20, true);
        summary = text(box, "", 16, false);
        button(box, "Отправить отчёт", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareReport();
            }
        });
        button(box, "Отправить последнюю запись", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareRecording();
            }
        });
        button(box, "Очистить отчёт", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Report.clear(MainActivity.this);
                render();
            }
        });

        text(box, "Подробный лог", 20, true);
        log = text(box, "", 13, false);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The Bluetooth permission may have been granted after the app started.
        PhoneState.watch(this);
        refresh.run();
    }

    @Override
    protected void onPause() {
        main.removeCallbacks(refresh);
        super.onPause();
    }

    private void render() {
        permissions.setText((missingPermissions().isEmpty() ? "✓  " : "") + "1. Дать разрешения");
        role.setText((hasRole() ? "✓  " : "") + "2. Включить перехват звонка");
        summary.setText(Report.summary(this));
        String now = Report.read(this);
        if (!now.equals(shownLog)) {
            shownLog = now;
            log.setText(now.isEmpty() ? "Пока пусто." : Report.tail(now, 8000));
        }
    }

    // --- Setup ---

    private List<String> missingPermissions() {
        List<String> all = new ArrayList<>();
        all.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= 31) all.add(Manifest.permission.BLUETOOTH_CONNECT);
        if (Build.VERSION.SDK_INT >= 33) all.add(Manifest.permission.POST_NOTIFICATIONS);
        List<String> missing = new ArrayList<>();
        for (String p : all) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) missing.add(p);
        }
        return missing;
    }

    private void askPermissions() {
        List<String> missing = missingPermissions();
        if (missing.isEmpty()) {
            toast("Разрешения уже есть");
            return;
        }
        requestPermissions(missing.toArray(new String[0]), ASK_PERMISSIONS);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        if (!missingPermissions().isEmpty()) {
            hint.setText("Не хватает разрешений. Открой настройки телефона, Приложения, «Проверка часов», Разрешения и включи микрофон, "
                + "устройства поблизости и уведомления.");
        } else {
            hint.setText("");
        }
        render();
    }

    private RoleManager roles() {
        return getSystemService(RoleManager.class);
    }

    private boolean hasRole() {
        RoleManager r = roles();
        return r != null && r.isRoleHeld(RoleManager.ROLE_CALL_REDIRECTION);
    }

    private void askRole() {
        RoleManager r = roles();
        if (r == null || !r.isRoleAvailable(RoleManager.ROLE_CALL_REDIRECTION)) {
            hint.setText("На этом телефоне нет перехвата звонков, приложение работать не будет.");
            Report.result(this, Report.REDIRECT, false, "в телефоне нет роли перехвата звонков");
            return;
        }
        if (hasRole()) {
            toast("Перехват уже включён");
            return;
        }
        startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_CALL_REDIRECTION), ASK_ROLE);
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code != ASK_ROLE) return;
        if (hasRole()) {
            hint.setText("");
            Report.log(this, "роль перехвата звонков получена");
        } else {
            hint.setText("Перехват не включён. Если Android написал про ограниченную настройку: настройки телефона, Приложения, "
                + "«Проверка часов», меню с тремя точками, «Разрешить ограниченные настройки». Потом повтори шаг 2.");
            Report.log(this, "роль перехвата звонков не выдана, код " + result);
        }
        render();
    }

    private void addContact(String name, String number) {
        Intent i = new Intent(ContactsContract.Intents.Insert.ACTION)
            .setType(ContactsContract.RawContacts.CONTENT_TYPE)
            .putExtra(ContactsContract.Intents.Insert.NAME, name)
            .putExtra(ContactsContract.Intents.Insert.PHONE, number)
            .putExtra(ContactsContract.Intents.Insert.PHONE_TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            // Some contacts apps support only the older intent.
            open(new Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI).putExtras(i),
                "Приложение контактов не открылось. Создай контакт вручную: " + name + ", " + number);
        }
    }

    // --- Sharing, only on tap ---

    private void shareReport() {
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Проверка часов")
            .putExtra(Intent.EXTRA_TEXT, Report.full(this));
        open(Intent.createChooser(i, "Отправить отчёт"), "Нет приложения для отправки");
    }

    private void shareRecording() {
        String last = Report.lastRecording(this);
        if (last == null) {
            toast("Записей пока нет");
            return;
        }
        Uri uri = Uri.parse(last);
        Intent i = new Intent(Intent.ACTION_SEND).setType("audio/x-wav")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("", uri));
        open(Intent.createChooser(i, "Отправить запись"), "Нет приложения для отправки");
    }

    private void open(Intent i, String ifMissing) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            hint.setText(ifMissing);
        }
    }

    // --- Views ---

    private TextView text(LinearLayout box, String s, int sp, boolean heading) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(sp);
        v.setLineSpacing(0, 1.2f);
        v.setPadding(0, dp(heading ? 24 : 6), 0, dp(6));
        if (heading) {
            v.setTypeface(Typeface.DEFAULT_BOLD);
            v.setAccessibilityHeading(true);
        }
        box.addView(v);
        return v;
    }

    private Button button(LinearLayout box, String s, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setMinHeight(dp(48));
        b.setOnClickListener(onClick);
        box.addView(b, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return b;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
