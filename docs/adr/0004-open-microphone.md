# 4. The microphone stays open during the whole call

26 December 2026

## Context

Version 0.1.1 opened the microphone after the beep. I counted aloud from one, and the recording started at eight.

The beep was a streaming `AudioTrack` shorter than its buffer. Android [does not start such a track](https://developer.android.com/reference/android/media/AudioTrack#play()) until the buffer is full, so the beep was never heard. The app waited 3 seconds for it to finish and only then opened the microphone.

## Decision

- Record from the answer to the hang-up into a ring buffer. A phrase starts where the app stopped talking, not at the beep.
- The beep is a static track. It sounds at once and nothing waits for it.

## Consequences

The microphone may pick up the voice of the app itself. This does not matter yet, because sound recorded while the app talks is not used.

## Revisit when

I want to interrupt Claude in the middle of an answer. Then the echo has to be measured first.
