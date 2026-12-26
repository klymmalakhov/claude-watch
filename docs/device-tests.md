# Device tests

Redmi Watch 5 Active, Samsung Galaxy S21 FE (SM-G990E, Android 16). The numbers come from the report of the app. Peaks are out of 32767.

| Version | Date | Contact | Phone | Result |
| :- | :- | :- | :- | :- |
| 0.1.0 | 26 Dec 2026 | Клод | locked | Connected after 2.6 s. Sound on the watch 98% of 64 s, one drop of 0.3 s. Two phrases heard, peak about 24000. **The next call failed**: "A call is already in progress on your phone" |
| 0.1.1 | 26 Dec 2026 | Клод Заметка | unlocked | Connected after 1.1 s. Sound on the watch 100% of 114 s. A note of 1 min 44 s without gaps, peaks from 12000 to 24500. Hanging up on the watch saved the file in 0.5 s. Recording started only 10.9 s after dialling |
| 0.1.1 | 26 Dec 2026 | Клод | locked | A second call, 4 minutes after the first one. Connected after 1.1 s, sound 100% of 60 s, three phrases of three. **The first 3 s of a phrase were lost**: I counted from one, it heard me from eight |
| 0.1.2 | 26 Dec 2026 | Клод | locked | Connected after 1.1 s, sound 100% of 38 s, three phrases of three, each from its first word. The beep comes 0.5 s after the app stops talking |

## Not tested yet

- 10 calls in a row
- a note longer than two minutes, or with the phone locked
- words before the beep, on a real watch (the simulator covers them)
- echo: in the last run the microphone once reached 19510 while the app was talking. The report cannot tell whether that was echo or me
- any other watch or phone
