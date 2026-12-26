# 3. Speech recognition runs on the phone

26 December 2026. Not built yet.

## Context

I speak Russian. Notes have to work without a network.

| Option | For | Against |
| :- | :- | :- |
| **GigaAM v3 with [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)** | Works offline, my voice stays on the phone | 232 MB on disk, about 0.5 GB of memory |
| A cloud service with Whisper | Nothing to ship | Needs a network, sends my voice to a third party |
| Speech recognition of Android | Nothing to ship | Offline Russian depends on the phone |

## Decision

GigaAM v3 on the phone.

I ran it on a server over a 104 second note recorded by the watch at 10 cm, 40 to 50 cm and arm's length. It took 6 seconds on two cores. A second model agreed with it in 98 words of 106. The exact error rate is not measured yet, and neither is the speed on the phone.

## Consequences

Names come out wrong, "Клод" turns into "Клот". Claude has to be told that the text comes from speech recognition.

## Revisit when

More than 10% of the words are wrong, or a phrase of 10 seconds takes longer than 2 seconds on the phone.
