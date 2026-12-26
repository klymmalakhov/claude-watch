# claude-watch

[![build](https://github.com/klymmalakhov/claude-watch/actions/workflows/build.yml/badge.svg)](https://github.com/klymmalakhov/claude-watch/actions/workflows/build.yml)

I want to talk to Claude from my wrist. My watch is a Redmi Watch 5 Active. It is cheap, it has no app store and it rejects third-party apps. But it can make phone calls over Bluetooth, so it already has everything I need: a microphone, a speaker and a list of contacts.

So the watch calls a contact named "Клод" (Claude in Russian). An Android app on my phone catches the call before it gets to the mobile network and answers it. After that the watch is just a wireless microphone and speaker for the app.

**Claude is not connected yet.** This version proves that the calls work: it repeats what you say and records voice notes. The phone can stay locked in a pocket. Speech recognition and Claude come next, see the [roadmap](#roadmap).

## How it works

```mermaid
sequenceDiagram
    participant W as Watch
    participant T as Android Telecom
    participant A as App on the phone
    participant N as Mobile network
    W->>T: call "Клод" over Bluetooth
    T->>A: outgoing call to +21400000000, what do I do?
    A->>T: redirect it to my own phone account
    T->>A: here is the call
    A->>W: answers after 1 second
    Note over W,A: a normal call, the sound goes over Bluetooth
    W->>A: hang up
    W->>T: call any other number
    T->>A: outgoing call, what do I do?
    A->>T: leave it as it is
    T->>N: a usual phone call
```

1. For the phone, the watch is a Bluetooth headset (Hands-Free Profile). When you pick a contact on the watch, the watch asks the phone to dial it.
2. Android first asks the app that holds the call redirection role. That is this app.
3. If the number belongs to one of its two contacts, the app redirects the call to its own phone account (`CallRedirectionService.redirectCall()`). Any other call goes out unchanged and is not logged.
4. Android hands the call to the app's `ConnectionService`, and the app answers it. The watch shows an ordinary call with a hang-up button.
5. The sound goes over the Bluetooth voice channel (SCO). The app records the microphone of the watch and plays its voice through the speaker of the watch.

The call never reaches the mobile network, so it costs nothing.

## What you need

- A phone with Android 10 or newer. Older versions have no call redirection.
- A watch that can call contacts over Bluetooth. Nothing is installed on the watch.
- A Russian text-to-speech voice on the phone. The app speaks Russian for now.

| Watch | Phone | Result |
| :- | :- | :- |
| Redmi Watch 5 Active | Samsung Galaxy S21 FE, Android 16 | Works, see [device tests](docs/device-tests.md) |

If you try another pair, please open an issue with the report from the app.

## Setup

The buttons are in Russian, so here they are with a translation.

1. Install the APK from the [releases](https://github.com/klymmalakhov/claude-watch/releases), or [build](#build) it. On the phone it is called «Проверка часов» (Watch check).
2. Tap «1. Дать разрешения» (Grant permissions) and allow the microphone, nearby devices and notifications.
3. Tap «2. Включить перехват звонка» (Turn on call redirection) and choose the app. If Android says that the setting is restricted, open the phone settings, Apps, «Проверка часов», the menu with three dots, "Allow restricted settings", and tap the button again.
4. Tap «3. Создать контакт «Клод»» and «4. Создать контакт «Клод Заметка»» to save both contacts.
5. In Mi Fitness open the watch, Apps, Favorite contacts, and add both of them. Bluetooth calls must be turned on in the watch. If you have no such screen, dial 0021400000000 on the watch.
6. If the phone has two SIM cards, choose a default one for calls. Otherwise Android waits until you pick a SIM and only then asks the app.

Lock the phone, put it in your pocket and call one of the contacts from the watch. It connects in about a second.

| Contact | Number | What happens |
| :- | :- | :- |
| Клод | +21400000000 | Echo test. Say a phrase after the beep and hear it back, three times |
| Клод Заметка (Claude Note) | +21400000001 | Voice note. Talk after the beep, hang up to save. Up to 10 minutes, saved as a WAV file in Downloads/WatchProbe |

No country has the code +214, so these numbers cannot belong to anybody.

## Permissions

| What | Why |
| :- | :- |
| Call redirection role | To catch calls to the two contacts. Only one app on the phone can have this role |
| Microphone | To hear you during the call |
| Nearby devices | To check after the call that the voice channel to the watch is closed |
| Notifications | The hang-up button on the phone and short texts for the watch |
| Own calls, audio settings, foreground service | Granted at install. The app needs them to answer the call and to keep recording while the phone is locked |

There is no internet permission. Recordings and the log stay on the phone until you share them.

## If something goes wrong

- **The watch says "A call is already in progress on your phone".** Turn Bluetooth off on the phone, wait 10 seconds and turn it on again. Version 0.1.0 left my watch like this after the first call, [here is the likely cause](docs/adr/0001-the-watch-makes-a-call.md).
- **The call goes to the mobile network.** The app has lost the call redirection role. Repeat step 3.
- **The call does not connect.** Tick «Запасной способ» (Fallback) in the app. It cancels the call from the watch and calls the watch back three seconds later.
- **Anything else.** Tap «Отправить отчёт» (Share report). It has the phone model, the result of every check and the log. There are no contacts and no other numbers in it.

## Build

Open the folder in Android Studio, or use JDK 17 and the Android SDK:

```sh
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
./gradlew test            # unit tests and the call simulator, about 4 minutes
./gradlew lint            # app/build/reports/lint-results-debug.html
```

GitHub Actions runs lint and all tests for every pull request and every push to `main`, and attaches the debug APK to the run. To publish a version, raise `versionCode` and `versionName` in `app/build.gradle.kts`, then open Actions, release, Run workflow. It builds a signed APK and creates the release with its tag.

The debug build is a separate app, `dev.klym.watchprobe.dev`, and installs next to the release. Only one of them can hold the call redirection role, so repeat step 2 of the [setup](#setup) in the one you want to use.

### Signing

One constant key signs both builds in GitHub Actions, so each APK installs over the previous one of the same kind. It comes from two repository secrets:

| Secret | What |
| :- | :- |
| `SIGNING_KEY` | A PKCS12 keystore in Base64, the key inside has the alias `claude-watch` |
| `SIGNING_PASSWORD` | The password of the keystore |

Without them, for example in a fork, the debug build uses the usual debug key, and a new one is made for every run. Uninstall the previous build before you install such an APK. The release job stops with an error.

## Tests

I cannot put a watch into CI. Instead, `simulator/` has fake Android classes for calls, audio and services, plus a simple model of the watch and of a person who talks. The call code of the app runs on top of them on a plain JVM, up to 20 times faster than real time.

It goes through 30 calls: three in a row, a hang-up at every stage, a call that Android never delivers, a person who starts talking before the beep, an echo, a dead microphone and so on. The bug with lost words that I had on the real watch is one of them. The stale call from version 0.1.0 is modelled only by my guess about its cause, so for that one trust the [device tests](docs/device-tests.md).

## Project layout

```text
app/          Android app, Java and Kotlin, no libraries except the Kotlin one
simulator/    fake Android classes and call tests
docs/adr/     decisions and the reasons for them
SPEC.md       what the first full version has to do
```

## Roadmap

- [x] A conversation and a voice note over a call from the watch
- [ ] Speech recognition on the phone, answers from Claude read aloud on the watch
- [ ] Voice notes sent to Claude
- [ ] Several chats, one contact for each
- [ ] English interface and voice

## Limits

- Android only.
- During a call the watch shows only the call screen, so there is no text on it.
- Emergency numbers are left alone like any other number. This is covered by tests, I have not made real emergency calls.

## Credits

[AgentX](https://github.com/anis-marrouchi/agentx) by Anis Marrouchi showed that a call can carry a conversation with an assistant on a Redmi Watch 6 Lite. The detection of the end of a phrase and the way to keep the sound on the watch come from there.

This is a personal project. It is not affiliated with Anthropic or Xiaomi.

## License

[MIT](LICENSE). The parts from AgentX are MIT too, see [NOTICE.txt](app/src/main/assets/NOTICE.txt).
