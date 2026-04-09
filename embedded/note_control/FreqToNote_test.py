import unittest

from embedded.note_control.FreqToNote import FreqToNote

class TestFreqToNote(unittest.TestCase):

    ###########################################################################
    # edge cases, ensuring valid signal/confidence. Edge tests include: 
    #   - low confidence, expects low confidence output
    #   - frequency out of bounds, expects a input out of bounds message
    ###########################################################################

    def test_low_confidence(self):
        tuning_set_notes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuning_set_freq_ref = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        low_confidence = 0.5

        tuner = FreqToNote(tuning_set_notes, tuning_set_freq_ref)
        # test low confidence on the low E2 string
        result = tuner.note_tuned(82.41, 5, low_confidence) 
        self.assertEqual(result, ("confidence too low, play string", None))

    def test_freq_too_low(self):
        tuning_set_notes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuning_set_freq_ref = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        confidence = 0.8

        tuner = FreqToNote(tuning_set_notes, tuning_set_freq_ref)

        # test frequency below acceptable range
        result = tuner.note_tuned(50, 5, confidence) 
        self.assertEqual(result, ("input freq out of bounds", None))

    def test_freq_too_high(self):
        tuning_set_notes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuning_set_freq_ref = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        confidence = 0.8

        tuner = FreqToNote(tuning_set_notes, tuning_set_freq_ref)

        # test frequency above acceptable range
        result = tuner.note_tuned(500, 5, confidence) 
        self.assertEqual(result, ("input freq out of bounds", None))
    
    ###########################################################################
    # Tuning tests. Compare an expected note value against a sharp, flat, or
    # in tune frequency. Test class simulates yin pitch class. Different notes
    # input are tested, as well as determining sharp/flat/in-tune. 
    ###########################################################################

    def test_in_tune_E2(self):
        tuning_set_notes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuning_set_freq_ref = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        confidence = 0.9

        tuner = FreqToNote(tuning_set_notes, tuning_set_freq_ref)

        # test frequency above acceptable range
        result = tuner.note_tuned(82.45, 5, confidence) 
        self.assertEqual(result, ("E2", "in_tune"))

    def test_flat_A2(self):
        tuning_set_notes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuning_set_freq_ref = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        confidence = 0.85

        tuner = FreqToNote(tuning_set_notes, tuning_set_freq_ref)

        # test frequency above acceptable range
        result = tuner.note_tuned(108.9, 4, confidence) 
        self.assertEqual(result, ("A2", "flat"))

    def test_sharp_G3(self):
        tuning_set_notes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuning_set_freq_ref = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        confidence = 0.801

        tuner = FreqToNote(tuning_set_notes, tuning_set_freq_ref)

        # test frequency above acceptable range
        result = tuner.note_tuned(197.8, 2, confidence) 
        self.assertEqual(result, ("G3", "sharp"))

if __name__ == "__main__":
    unittest.main()