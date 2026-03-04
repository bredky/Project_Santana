import sounddevice as sd
import numpy as np
import time as ty

import sys
import os

project_root = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
sys.path.append(os.path.join(project_root, 'frequency_mapping'))
sys.path.append(os.path.join(project_root, 'YinPitch'))

from yin_pitch import yin_pitch
from FreqToNote import assignFreqToNote

SAMPLE_RATE = 44100
FRAME_SIZE = 4096
HOP_SIZE = 1024
DEVICE_INDEX = 1

SLEEP_MULTIPLIER = 5.0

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
        frame = buffer.copy()
        rms = np.sqrt(np.mean(frame**2))

        if rms > 0.01:
            # estimate fundamental between 70–400 Hz, typical speech range
            freq, conf = yin_pitch(frame, SAMPLE_RATE, 70, 400)
            if freq is not None and conf is not None:
                note, result = assignFreqToNote(freq, conf)
                if note is not None and result is not None:
                    print("Note:",note," Result:",result," freq:",freq," conf:",conf)
            
        ty.sleep((HOP_SIZE / SAMPLE_RATE) * SLEEP_MULTIPLIER)
        pass