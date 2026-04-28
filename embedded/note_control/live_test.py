"""Standalone audio + YIN smoke test for manual debugging on a Pi.

Run this file directly to verify that ``sounddevice`` is configured, the
default microphone is reachable, and :func:`yin_pitch` is producing
reasonable estimates. The script prints frequency and confidence for
every loud-enough frame and runs forever — there is no exit condition.
It is not part of the production code path; the live tuning loop lives
in :class:`embedded.note_control.string_tuning.TuningSession`.
"""

import sounddevice as sd
import numpy as np
import time as ty
from yin_pitch import yin_pitch 

SAMPLE_RATE = 44100
FRAME_SIZE = 4096
HOP_SIZE = 1024
DEVICE_INDEX = 0

buffer = np.zeros(FRAME_SIZE)
recent_freqs = []

def audio_callback(indata, frames, time, status):
    global buffer, recent_freqs

    new_samples = indata[:, 0]

    n = len(new_samples)

    # slide circular buffer left by n samples
    buffer[:-n] = buffer[n:]

    # append newest audio at the tail
    buffer[-n:] = new_samples

    #rms_chunk = float(np.sqrt(np.mean(new_samples**2)))
    #peak_chunk = float(np.max(np.abs(new_samples)))
    #if peak_chunk > 0.01:
    #    print("chunk rms/peak:", rms_chunk, peak_chunk, "status:", status)
    


with sd.InputStream(
    device=DEVICE_INDEX,
    samplerate=SAMPLE_RATE,
    channels=1,
    blocksize=HOP_SIZE,
    dtype='float32',
    callback=audio_callback
):
    print("Listening...")
    while True:
        #print(np.sqrt(np.mean(buffer**2)))
        frame = buffer.copy()
        rms = np.sqrt(np.mean(frame**2))

        if rms > 0.01:
            # estimate fundamental between 70–400 Hz, typical speech range
            freq, conf = yin_pitch(frame, SAMPLE_RATE, 70, 400)
            print("freq:",freq," conf:",conf)

        # sleep one hop to keep real-time cadence
        ty.sleep(HOP_SIZE / SAMPLE_RATE)
        pass
