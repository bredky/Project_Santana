# this class handles the signal processing of the guitars output and converts
# the signal into a corresponding frequency, and then based on that frequency,
# converts it into a lettered note value, ie: 440hz --> A4

import numpy as np
import sounddevice as sd
from scipy.signal import butter, lfilter, get_window
import math
import queue
import threading
import time


SAMPLE_RATE = 44100         # Standard sampling frequency, high enough to avoid aliasing
FFT_SIZE = 8192             
HOP_SIZE = FFT_SIZE
MIN_FREQ = 70               # Guitar lower bound TODO: Change to allow low C tuning
MAX_FREQ = 400              # High E upper bound
STABILITY_FRAMES = 4        # The number of consistent frames before updating
A4_FREQ = 440.0

# Standard guitar tuning (hz)
# TODO: change to allow queries to tuning database
STANDARD_TUNING = {
    "E2": 82.41,
    "A2": 110.00,
    "D3": 146.83,
    "G3": 196.00,
    "B3": 246.94,
    "E4": 329.63
}

###################################
# Signal Processing Utility
# Convert signal into usable HZ int
###################################

def bandpass_filter(signal, lowcut=70, highcut=400, fs=44100, order=4):
    nyq = 0.5 * fs
    low = lowcut / nyq
    high = highcut / nyq
    b, a = butter(order, [low, high], btype='band')
    return lfilter(b, a, signal)

def parabolic_interpolation(mag, peakIndex):
    """Sub-bin frequency refinement using parabolic interpolation."""
    if peakIndex <= 0 or peakIndex >= len(mag) - 1:
        return peakIndex
    
    alpha = magnitude[peakIndex - 1]
    beta = magnitude[peakIndex]
    gamma = magnitude[peakIndex + 1]

    denominator = alpha - 2 * beta + gamma
    if denominator == 0:
        return peakIndex
    
    delta = 0.5 * (alpha - gamma) / denominator
    return peakIndex + delta


def harmoninc_product_spectrum(mag, maxHarmonics=4):
    """HPS reinforces fundamental frequency. """
    hps = mag.copy()
    for harmonic in range(2, maxHarmonics + 1):
        downsampled = magnitude[::harmonic]
        hps[:len(downsampled)] *= downsampled
    return hps


def frequency_to_midi(freq):
    return 69 + 12 * math.log2(freq / A4_FREQ)

def midi_to_note(midiNumber):
    noteNames = ['C', 'C#', 'D', 'D#', 'E', 'F', 'F#', 'G', 'G#', 'A', 'A#', 'B']
    midiInt = int(round(midiNumber))
    note = noteNames[midiInt % 12]
    octave = (midiInt // 12) - 1
    return f"{note}{octave}"

def cents_off(measured, reference): # Dont need this method?
    return 1200 * math.log2(measured / reference)

######################
# Core pitch detection
######################