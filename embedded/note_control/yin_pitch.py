"""YIN-based pitch detection for the embedded tuner.

This module implements the YIN algorithm (de Cheveigne & Kawahara, 2002)
for estimating the fundamental frequency of a windowed audio frame. YIN
was chosen over autocorrelation and FFT-based methods because it is more
robust on plucked-string signals where the fundamental can be quieter
than the upper harmonics.

The public entry point is :func:`yin_pitch`. The other functions
(:func:`difference_function`, :func:`cumulative_mean_normalized_difference`,
:func:`absolute_threshold`, :func:`parabolic_interpolation`,
:func:`bandpass_filter`) implement the four canonical YIN steps and are
exported so unit tests can exercise them in isolation.

Returned confidence values are ``1 - cmnd[tau]`` and lie in ``[0, 1]``;
the consumer (typically :class:`FreqToNote`) thresholds at 0.8 to drop
noisy frames before they reach the user.
"""

from math import floor, ceil
import numpy as np
from scipy.signal import butter, filtfilt


def bandpass_filter(frame, sample_rate, low, high):
    """Butterworth band‑pass filter to isolate expected pitch range."""
    nyquist = 0.5 * sample_rate
    low_norm = low / nyquist
    high_norm = high / nyquist

    b, a = butter(4, [low_norm, high_norm], btype='band')
    return filtfilt(b, a, frame)

def difference_function(frame: np.ndarray, tau_max: int) -> np.ndarray:
    """Squared difference for each lag τ (YIN step 1)."""
    N = len(frame)
    d = np.zeros(tau_max + 1)

    for tau in range(1, tau_max + 1):
        diff = frame[:N - tau] - frame[tau:]
        d[tau] = np.sum(diff * diff)

    return d


def cumulative_mean_normalized_difference(d: np.ndarray) -> np.ndarray:
    """Normalize by cumulative mean to flatten growth with τ (YIN step 2)."""
    cmnd = np.zeros_like(d)
    cmnd[0] = 1.0

    cumulative_sum = 0.0
    for tau in range(1, len(d)):
        cumulative_sum += d[tau]
        if cumulative_sum < 1e-12:
            cmnd[tau] = 1.0
        else:
            cmnd[tau] = d[tau] * tau / cumulative_sum

    return cmnd


def absolute_threshold(cmnd: np.ndarray,
                       threshold: float,
                       tau_min: int,
                       tau_max: int) -> int | None:
    """Pick first τ under threshold then slide to local minimum (YIN step 3)."""
    for tau in range(max(2, tau_min), tau_max + 1):
        if cmnd[tau] < threshold:
            while tau + 1 <= tau_max and cmnd[tau + 1] < cmnd[tau]:
                tau += 1
            return tau

    # fallback to global minimum in range
    region = cmnd[tau_min:tau_max + 1]
    if len(region) == 0:
        return None

    return tau_min + np.argmin(region)


def parabolic_interpolation(cmnd: np.ndarray, tau: int) -> float:
    """Refine τ with a parabola through (τ-1, τ, τ+1)."""
    if tau <= 0 or tau >= len(cmnd) - 1:
        return float(tau)

    y0 = cmnd[tau - 1]
    y1 = cmnd[tau]
    y2 = cmnd[tau + 1]

    denom = y0 - 2 * y1 + y2
    if abs(denom) < 1e-12:
        return float(tau)

    delta = (y0 - y2) / (2 * denom)
    return tau + delta


def yin_pitch(frame: np.ndarray,
              sample_rate_hz: int,
              min_freq_hz: float,
              max_freq_hz: float,
              threshold: float = 0.1,
              rms_threshold: float = 1e-4) -> tuple[float | None, float]:

    """Return (frequency_hz, confidence) using the YIN pitch algorithm."""
    # remove DC
    frame = frame - np.mean(frame)

    # silence gate
    if np.sqrt(np.mean(frame * frame)) < rms_threshold:
        return None, 0.0

    # confine spectrum to vocal/instrument range of interest
    frame = bandpass_filter(frame, sample_rate_hz, min_freq_hz, max_freq_hz)

    # drop first 20 ms to avoid capture transients
    frame = frame[int(0.02 * sample_rate_hz):]

    # apply Hann window to reduce spectral leakage
    frame = frame * np.hanning(len(frame))

    tau_min = floor(sample_rate_hz / max_freq_hz)
    tau_max = ceil(sample_rate_hz / min_freq_hz)
    tau_max = min(tau_max, len(frame) - 1)

    d = difference_function(frame, tau_max)
    cmnd = cumulative_mean_normalized_difference(d)

    tau = absolute_threshold(cmnd, threshold, tau_min, tau_max)
    if tau is None:
        return None, 0.0

    confidence = 1 - cmnd[tau]

    tau_refined = parabolic_interpolation(cmnd, tau)
    if tau_refined <= 0:
        return None, 0.0

    frequency = sample_rate_hz / tau_refined
    return frequency, confidence

