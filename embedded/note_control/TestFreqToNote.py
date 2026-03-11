import unittest

from embedded.note_control.FreqToNote import FreqToNote

# TODO: adjust test cases for new FreqToNote
class TestFreqToNote(unittest.TestCase):

    """
    # low confidence 
    def testLowConfidence(self):
        result = assignFreqToNote(82.41, 0.50)
        self.assertIsNone(result)

    # frequency out of bounds (high)
    def testFreqTooHigh(self):
        result = assignFreqToNote(40.0, 0.90)
        self.assertIsNone(result)

    # frequency out of bounds (low)
    def testFreqTooLow(self):
        result = assignFreqToNote(500.0, 0.90)
        self.assertIsNone(result)
    
    # test in tune E2
    def testInTuneE2(self):
        result = assignFreqToNote(82.41, 0.95)
        self.assertEqual(result, ("E2", "in_tune"))

    # test flat A2
    def testFlatA2(self):
        result = assignFreqToNote(108.5, .95)
        self.assertEqual(result[0], "A2")
        self.assertEqual(result[1], "flat")

    # test sharp G3
    def testSharpG3(self):
        result = assignFreqToNote(198.0, 0.95)
        self.assertEqual(result[0], "G3")
        self.assertEqual(result[1], "sharp")
    """
    #TODO: test further edge cases, sprint 2?

    ################################################
    # edge cases, ensuring valid signal/confidence #
    ################################################

    def testLowConfidence(self):
        tuningSetNotes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuningSetFreqRef = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        lowConfidence = 0.5

        tuner = FreqToNote(tuningSetNotes, tuningSetFreqRef)
        # test low confidence on the low E2 string
        result = tuner.noteTuned(82.41, 5, lowConfidence) 
        self.assertEqual(result, "confidence too low, play string")

    def testFreqTooLow(self):
        tuningSetNotes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuningSetFreqRef = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        confidence = 0.8

        tuner = FreqToNote(tuningSetNotes, tuningSetFreqRef)

        # test frequency below acceptable range
        result = tuner.noteTuned(50, 5, confidence) 
        self.assertEqual(result, "input freq out of bounds")

    def testFreqTooHigh(self):
        tuningSetNotes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuningSetFreqRef = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        confidence = 0.8

        tuner = FreqToNote(tuningSetNotes, tuningSetFreqRef)

        # test frequency above acceptable range
        result = tuner.noteTuned(500, 5, confidence) 
        self.assertEqual(result, "input freq out of bounds")
    
    ################
    # tuning tests #
    ################

    def testInTuneE2(self):
        tuningSetNotes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuningSetFreqRef = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        confidence = 0.9

        tuner = FreqToNote(tuningSetNotes, tuningSetFreqRef)

        # test frequency above acceptable range
        result = tuner.noteTuned(82.45, 5, confidence) 
        self.assertEqual(result, ("E2", "in_tune"))

    def testFlatA2(self):
        tuningSetNotes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuningSetFreqRef = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        confidence = 0.85

        tuner = FreqToNote(tuningSetNotes, tuningSetFreqRef)

        # test frequency above acceptable range
        result = tuner.noteTuned(108.9, 4, confidence) 
        self.assertEqual(result, ("A2", "flat"))

    def testSharpG3(self):
        tuningSetNotes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        tuningSetFreqRef = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
        confidence = 0.801

        tuner = FreqToNote(tuningSetNotes, tuningSetFreqRef)

        # test frequency above acceptable range
        result = tuner.noteTuned(197.8, 2, confidence) 
        self.assertEqual(result, ("G3", "sharp"))

if __name__ == "__main__":
    unittest.main()