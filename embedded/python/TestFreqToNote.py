import unittest

from FreqToNote import assignFreqToNote

class TestFreqToNote(unittest.TestCase):

    # low confidence 
    def testLowConfidence(self):
        result = assignFreqToNote(82.41, 0.50)
        self.assertEqual(result, (None, None))

    # frequency out of bounds (high)
    def testFreqTooHigh(self):
        result = assignFreqToNote(40.0, 0.90)
        self.assertEqual(result, (None, None))

    # frequency out of bounds (low)
    def testFreqTooLow(self):
        result = assignFreqToNote(500.0, 0.90)
        self.assertEqual(result, (None, None))
    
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

if __name__ == "__main__":
    unittest.main()