"""Legacy interactive tuning prototype kept for manual hardware bring-up.

This file predates :class:`embedded.note_control.string_tuning.TuningSession`
and is not used by the production FastAPI core. It is retained as a small
end-to-end demo that can be run directly on a Pi from a shell to validate
that the audio device and YIN estimator are wired up correctly. It uses
module-level globals and a blocking ``input()`` prompt, which is why it
is unsuitable for use behind a web API.

For the production code path see
:func:`embedded.note_control.string_tuning.create_session` and
:mod:`embedded.core.api`.
"""

import sounddevice as sd
import numpy as np
import time as ty

from embedded.note_control.yin_pitch import yin_pitch
from embedded.note_control.FreqToNote import FreqToNote

SAMPLE_RATE = 44100
FRAME_SIZE = 4096
HOP_SIZE = 1024
DEVICE_INDEX = 0

SLEEP_MULTIPLIER = 5.0

buffer = np.zeros(FRAME_SIZE)
recent_freqs = []
global inTunes
global strIndex
global state
inTunes = 0
strIndex = 0
state = True

tuningSetNotes = ["E4", "B3", "G3", "D3", "A2", "E2"]
tuningSetFreqRef = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
lowConfidence = 0.5

tuner = FreqToNote(tuningSetNotes, tuningSetFreqRef)

def audio_callback(indata, frames, time, status):
    global buffer, recent_freqs

    new_samples = indata[:, 0]

    n = len(new_samples)

    # slide circular buffer left by n samples
    buffer[:-n] = buffer[n:]

    # append newest audio at the tail
    buffer[-n:] = new_samples

def stop():
    state = False

def nextString():
    global inTunes, strIndex
    next = input("Would you like to tune the next string? (y/n): ")
    if next.lower() == 'y':
        strIndex = (strIndex + 1) % 6
        inTunes = 0
    else:
        inTunes /= 2

with sd.InputStream(
    device=DEVICE_INDEX,
    samplerate=SAMPLE_RATE,
    channels=1,
    blocksize=HOP_SIZE,
    dtype='float32',
    callback=audio_callback
):
    print("Listening... play string ", tuningSetNotes[strIndex])
    
    while state:
        frame = buffer.copy()
        rms = np.sqrt(np.mean(frame**2))

        if rms > 0.01:
            # estimate fundamental between 70–400 Hz, typical speech range
            freq, conf = yin_pitch(frame, SAMPLE_RATE, 70, 400)
            if freq is not None and conf is not None:
                note, result = tuner.note_tuned(freq, strIndex, conf)
                if note is not None and result is not None:
                    if result == "in_tune":
                        inTunes += 1
                    if inTunes >= 10:
                        print("String", tuningSetNotes[strIndex], "is in tune!")
                        nextString()
                    else:
                        print("Note:",note," Result:",result," freq:",freq," conf:",conf)

            
        ty.sleep((HOP_SIZE / SAMPLE_RATE) * SLEEP_MULTIPLIER)
        pass
