# Takes in an input frequency reading and confidence value from signal handling
# module and based on frequency value assigns the corresponding open string, if
# the confidence value > 80%, else no note is read

import math
from typing import List, Optional, Tuple
class FreqToNote:
    # An array of strings is set, such that the highest string (E4) is set is the
    # 0th item in the array because musicians call the highest string the 1st
    # string, and for consistency's sake, that is the convention. 

    # tuning_set_notes = ["E4", "B3", "G3", "D3", "A2", "E2"]
    # tuning_set_freq_ref = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]

    # NOTE: The above commented code is a hard coded tuning set. Uncomment to test
    # or to guarantee standard tuning. With FastAPI, tuning sets will be imported
    # into this script. String index to tune will be imported with tuning set so
    # that the tuner doesn't have to 'guess' which string is being tuned. 

    # Frequency increases logarithmicly when measured on a linear frequency scale.
    # Ie, .5 hz difference might be unrecognizable on a higher frequency like 
    # E4(329.63 hz, ~2.6 cents) vs .5 hz difference could be a different note on 
    # lower frequency like E2(82.4 hz, ~10.5 cents). 

    TOLERANCE_CENTS = 5

    def __init__(self, tuning_set_notes: List[str], tuning_set_freq_ref: List[float]):
        if (len(tuning_set_notes) != 6) or (len(tuning_set_freq_ref) != 6):
            raise ValueError("Notes and frequncy reference arrays must be 6 (6 string guitar)")
        
        self.tuning_set_notes = tuning_set_notes
        self.tuning_set_freq_ref = tuning_set_freq_ref
        
        # cents calculation: f2 = f1 * 2^(c/1200) where c = TOLERANCE_CENTS
        # find upper/lower tuning bounds
        cents_multiplier = 2 ** (self.TOLERANCE_CENTS / 1200)

        self.tuning_set_freq_upper_lim = [
            f * cents_multiplier for f in tuning_set_freq_ref
        ]

        self.tuning_set_freq_lower_lim = [
            f / cents_multiplier for f in tuning_set_freq_ref
        ]

        # set frequency bounds
        self.freq_input_upper_bound = 400
        self.freq_input_lower_bound = 60

    # isNoteInTune compares the input frequency with the frequency at that strings
    # index. This method determines if a string is flat, sharp, or in-tune. 
    # tuning_set_notes is included for testing, although not necessary for essential
    # funcionality. tuning_set_notes may be removed in a later iteration, closer to 
    # product launch. 
    def note_tuned(self, freq: float, string_index: int, confidence: float):
        # check inputs
        if (confidence < 0.8):
            return "confidence too low, play string", None
        if (freq > self.freq_input_upper_bound) or (freq < self.freq_input_lower_bound):
            return "input freq out of bounds", None
        
        # determine tuning status
        if (freq < self.tuning_set_freq_lower_lim[string_index]): 
            # note is flat
            return self.tuning_set_notes[string_index], "flat"
            # turn motor to sharpen note
        elif (freq > self.tuning_set_freq_upper_lim[string_index]): 
            # note is sharp
            return self.tuning_set_notes[string_index], "sharp"
            # turn motor to flatten note
        else: 
            # note is properly tune
            return self.tuning_set_notes[string_index], "in_tune"

    # Backward-compatible wrapper for older call sites that still use camelCase.
    def noteTuned(self, freq: float, string_index: int, confidence: float):
        return self.note_tuned(freq, string_index, confidence)
