# 1. The watch makes a call, the app answers it

26 December 2026

## Context

The Redmi Watch 5 Active does not run third-party apps. I need its microphone and speaker for an app on the phone.

| Option | For | Against |
| :- | :- | :- |
| **A Bluetooth call** | Only public Android API. Mi Fitness stays as it is. Should work with other watches that can call | No text on the watch during a call |
| The unofficial protocol of the watch, like [Watch AI](https://github.com/drhack999/redmi-watch-5-active-ai) | Text on the screen | Tied to the model and firmware. Mi Fitness has to be disconnected |
| Own app or firmware on the watch | Everything is possible | The watch [rejects installs](https://github.com/cperales/probewatch/blob/main/docs/dynamic-app.md), and a bad firmware can brick it |

## Decision

The watch calls a contact. The app holds the call redirection role, redirects the call to its own phone account and answers it.

Android supports a redirect to another account, there is a [compatibility test](https://github.com/TeamWin/android_cts/blob/8b522dd4f374667149d5c0ad94c83a0979e653eb/tests/tests/telecom/src/android/telecom/cts/CallRedirectionServiceTest.java#L166) for it.

## Why the app does not ring back

Version 0.1.0 cancelled the call from the watch and called the watch back 1.5 seconds later. The first call worked. After it the watch refused to dial: "A call is already in progress on your phone", with no call on either device.

Android unbinds its Bluetooth service 2 seconds after a call. If a new call starts within that time, its end can get lost. AOSP [fixed such a bug](https://github.com/LineageOS/android_packages_services_Telecomm/commit/6df175693fd02916c458ecb9af841993c41b04dd) in November 2024. The Telecom code of Samsung is closed, so this is a likely cause and not a proven one.

With a redirect there is only one call and nothing to overlap. The ring-back stays as a fallback, with a pause of 3 seconds.

## Consequences

- The app is asked about every outgoing call. It leaves the others alone and does not log them.
- Only one app on the phone can hold the role.
- If the phone is off or Android has stopped the app, the watch has no Claude.

## Revisit when

Ten calls in a row do not work, or the watch gets an official way to run apps.
