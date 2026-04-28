"""Frequency-to-note comparison utilities for the tuner.

Given a detected frequency, a confidence value, and a target string, the
:class:`FreqToNote` class decides whether the string is flat, sharp, or in
tune relative to a configured preset. The pitch detection itself happens in
:mod:`embedded.note_control.yin_pitch`; this module only consumes its
output.

Pitch tolerance is expressed in cents (logarithmic semitone fractions)
because a fixed Hz tolerance is too tight on bass strings and too loose on
treble strings. A 5-cent tolerance corresponds to roughly +/-0.24 Hz at
E2 and +/-0.95 Hz at E4 — both well within the ear's ability to detect
"in tune".
"""

from typing import List


class FreqToNote:
    """Decide whether a measured pitch is flat, sharp, or in tune.

    String indices follow musical convention: index 0 is the highest string
    (typically E4 in standard tuning) and index 5 is the lowest (E2).
    Presets are passed in by the caller — there is no hard-coded tuning so
    custom tunings work without code changes.

    Attributes:
        tuning_set_notes: Note names indexed by string (e.g. ``["E4", ..., "E2"]``).
        tuning_set_freq_ref: Target frequency in Hz for each string.
        tuning_set_freq_upper_lim: Upper acceptance bound for each string,
            computed as ``f * 2 ** (TOLERANCE_CENTS / 1200)``.
        tuning_set_freq_lower_lim: Lower acceptance bound for each string.
        freq_input_upper_bound: Hz above which any reading is rejected as
            outside the guitar range (suppresses harmonics and noise).
        freq_input_lower_bound: Hz below which any reading is rejected.
    """

    TOLERANCE_CENTS = 5
    """Half-width of the in-tune window in cents. 5 cents is below the
    threshold most players can hear and is comfortably wider than the YIN
    estimator's residual jitter."""

    def __init__(self, tuning_set_notes: List[str], tuning_set_freq_ref: List[float]):
        """Build a comparator for a six-string preset.

        Args:
            tuning_set_notes: Six note names ordered high-string to low.
            tuning_set_freq_ref: Six target frequencies aligned with
                ``tuning_set_notes``.

        Raises:
            ValueError: If either list is not exactly six elements long.
        """
        if (len(tuning_set_notes) != 6) or (len(tuning_set_freq_ref) != 6):
            raise ValueError("Notes and frequncy reference arrays must be 6 (6 string guitar)")

        self.tuning_set_notes = tuning_set_notes
        self.tuning_set_freq_ref = tuning_set_freq_ref

        # cents calculation: f2 = f1 * 2^(c/1200) where c = TOLERANCE_CENTS
        cents_multiplier = 2 ** (self.TOLERANCE_CENTS / 1200)

        self.tuning_set_freq_upper_lim = [
            f * cents_multiplier for f in tuning_set_freq_ref
        ]

        self.tuning_set_freq_lower_lim = [
            f / cents_multiplier for f in tuning_set_freq_ref
        ]

        self.freq_input_upper_bound = 400
        self.freq_input_lower_bound = 60

    def note_tuned(self, freq: float, string_index: int, confidence: float):
        """Compare ``freq`` against the target for ``string_index``.

        Args:
            freq: Detected fundamental frequency in Hz.
            string_index: Zero-based index of the string under test.
            confidence: YIN confidence in ``[0, 1]``; readings below 0.8
                are discarded as untrustworthy.

        Returns:
            A 2-tuple ``(note, result)``. On a usable reading ``note`` is
            the string label and ``result`` is one of ``"flat"``,
            ``"sharp"``, or ``"in_tune"``. On a discarded reading the
            first element is a human-readable error string and the second
            is ``None`` — see :meth:`TuningSession._normalize_detection`
            for how those error strings map onto API status codes.
        """
        if (confidence < 0.8):
            return "confidence too low, play string", None
        if (freq > self.freq_input_upper_bound) or (freq < self.freq_input_lower_bound):
            return "input freq out of bounds", None

        if (freq < self.tuning_set_freq_lower_lim[string_index]):
            return self.tuning_set_notes[string_index], "flat"
        elif (freq > self.tuning_set_freq_upper_lim[string_index]):
            return self.tuning_set_notes[string_index], "sharp"
        else:
            return self.tuning_set_notes[string_index], "in_tune"

    def noteTuned(self, freq: float, string_index: int, confidence: float):
        """Backwards-compatible camelCase alias for :meth:`note_tuned`."""
        return self.note_tuned(freq, string_index, confidence)
