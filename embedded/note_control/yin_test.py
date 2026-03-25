import unittest
import numpy as np

from embedded.note_control.yin_pitch import yin_pitch


class TestYINPitch(unittest.TestCase):

    def setUp(self):
        self.sample_rate = 8000
        self.duration = 0.5
        self.t = np.linspace(
            0,
            self.duration,
            int(self.sample_rate * self.duration),
            endpoint=False
        )

    def test_pure_sine(self):
        freq_true = 110.0
        frame = np.sin(2 * np.pi * freq_true * self.t)

        freq, conf = yin_pitch(
            frame,
            self.sample_rate,
            70,
            400
        )

        self.assertIsNotNone(freq)
        self.assertAlmostEqual(freq, freq_true, delta=1.0)
        self.assertGreater(conf, 0.9)

    def test_with_noise(self):
        freq_true = 110.0
        frame = np.sin(2 * np.pi * freq_true * self.t)
        frame += 0.05 * np.random.randn(len(frame))

        freq, conf = yin_pitch(
            frame,
            self.sample_rate,
            70,
            400
        )

        self.assertIsNotNone(freq)
        self.assertAlmostEqual(freq, freq_true, delta=1.0)

    def test_with_harmonics(self):
        freq_true = 110.0
        frame = (
            np.sin(2 * np.pi * freq_true * self.t)
            + 0.5 * np.sin(2 * np.pi * 2 * freq_true * self.t)
            + 0.3 * np.sin(2 * np.pi * 3 * freq_true * self.t)
        )

        freq, conf = yin_pitch(
            frame,
            self.sample_rate,
            70,
            400
        )

        self.assertIsNotNone(freq)
        self.assertAlmostEqual(freq, freq_true, delta=1.0)

    def test_low_e_string(self):
        freq_true = 82.41
        frame = np.sin(2 * np.pi * freq_true * self.t)

        freq, conf = yin_pitch(
            frame,
            self.sample_rate,
            70,
            400
        )

        self.assertIsNotNone(freq)
        self.assertAlmostEqual(freq, freq_true, delta=1.0)


if __name__ == "__main__":
    unittest.main()