import os
import unittest
from unittest.mock import patch

from embedded.note_control.string_tuning import (
    HARDWARE_MODE_LISTEN_ONLY,
    HARDWARE_MODE_MOCK,
    TuningSession,
    create_session,
)


class TuningSessionModeTest(unittest.TestCase):
    def test_mock_motor_env_uses_listen_only_mode(self):
        with patch.dict(os.environ, {"MOCK_MOTOR": "true"}, clear=False):
            session = create_session()

        self.assertEqual(HARDWARE_MODE_LISTEN_ONLY, session.hardware_mode)
        self.assertFalse(session.motor_enabled)

    def test_mock_hardware_env_uses_mock_mode(self):
        with patch.dict(os.environ, {"MOCK_HARDWARE": "true"}, clear=False):
            session = create_session()

        self.assertEqual(HARDWARE_MODE_MOCK, session.hardware_mode)
        self.assertFalse(session.motor_enabled)

    def test_missing_servo_pin_falls_back_to_listen_only(self):
        with patch.dict(os.environ, {}, clear=True):
            session = TuningSession(tuning_mode="motor")

        self.assertEqual(HARDWARE_MODE_LISTEN_ONLY, session.hardware_mode)
        self.assertFalse(session.motor_enabled)

    def test_status_exposes_detection_and_mode_fields(self):
        session = TuningSession(tuning_mode="listen_only")
        session.current_hz = 110.0
        session.confidence = 0.92
        session.detected_note = "A"
        session.tuning_result = "in_tune"

        status = session.get_status()

        self.assertEqual(110.0, status["current_hz"])
        self.assertEqual(0.92, status["confidence"])
        self.assertEqual("A", status["detected_note"])
        self.assertEqual("in_tune", status["tuning_result"])
        self.assertEqual(HARDWARE_MODE_LISTEN_ONLY, status["hardware_mode"])
        self.assertFalse(status["motor_enabled"])


if __name__ == "__main__":
    unittest.main()
