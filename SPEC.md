# Specification of the first full version

The goal is to talk to Claude and to save thoughts from the watch without taking the phone out. It is made for one user.

What the current version already does is in the [device tests](docs/device-tests.md). Everything about Claude below is still to be built.

## Scenarios

1. **Question.** Contacts, "Клод". The watch connects by itself within a few seconds. A beep, a question, a pause, the answer read aloud, a beep again. Hanging up ends the conversation. Claude remembers earlier questions of the same chat.
2. **Thought.** Contacts, "Клод Заметка", a beep. Talk with any pauses, then hang up. The watch shows "Saved" with the first words. The note appears in the Claude app.
3. **No network.** Speech is recognised on the phone. The note waits and is sent later without any action.
4. **Continue on the phone.** A button opens this note or conversation in the Claude app.

## Not included

An app on the watch itself, text on the watch during a call, interrupting Claude, existing claude.ai chats, iPhone, Google Play.

## States

| State | What the user hears or sees |
| :- | :- |
| Connecting | A normal outgoing call. The phone shows a call screen with a hang-up button |
| Listening | A beep of 0.35 s. Words said before it are kept too |
| Thinking | A quiet tick every 4 s |
| Answer | Read aloud. After the call its text comes as a notification, the watch shows about 200 characters |
| Nothing heard | "I didn't catch that, say it again" |
| No network | "No connection. Saved, I will send it later" |
| No access | "The credits have run out" or "Check the key" |

## Acceptance criteria

- 10 calls in a row from the watch, 5 seconds apart, phone locked: 10 connections, no call goes to the network, Bluetooth is not touched in between.
- From dialling to the beep: 3 seconds at most, no greeting.
- A question of up to a minute is not cut.
- Words said right after Claude's answer, before the beep, are not lost. Check: count aloud from one.
- From the end of the question to the first word of the answer: 6 seconds at most in 8 cases out of 10.
- A note starts recording 3 seconds after dialling at the latest.
- A 5 minute note with three pauses of 10 seconds is saved in full, in airplane mode too.
- 20 phrases said into the watch: 10% wrong words at most.
- Ordinary calls go through unchanged. Emergency numbers are checked by tests only.
- No keys in the logs, in backups or in the APK.
- Screens on the phone meet WCAG 2.2 AA for contrast and size, and TalkBack reads everything.
