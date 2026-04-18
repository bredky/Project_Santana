import os
import sys
import threading
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

import numpy as np

try:
    from embedded.note_control import string_tuning
    from embedded.note_control.string_tuning import (
        DEFAULT_TUNING_FREQS,
        HARDWARE_MODE_LISTEN_ONLY,
        HARDWARE_MODE_MOCK,
        TuningSession,
        create_session,
    )
except ModuleNotFoundError:
    repo_root = Path(__file__).resolve().parents[2]
    if str(repo_root) not in sys.path:
        sys.path.insert(0, str(repo_root))
    from embedded.note_control import string_tuning
    from embedded.note_control.string_tuning import (
        DEFAULT_TUNING_FREQS,
        HARDWARE_MODE_LISTEN_ONLY,
        HARDWARE_MODE_MOCK,
        TuningSession,
        create_session,
    )


class FakeThread:
    def __init__(self, target=None, args=(), daemon=None):
        self.target = target
        self.args = args
        self.daemon = daemon
        self.started = False
        self.joined_with = None
        self._alive = True

    def start(self):
        self.started = True

    def is_alive(self):
        return self._alive

    def join(self, timeout=None):
        self.joined_with = timeout
        self._alive = False


class FakeInputStream:
    def __init__(self, **kwargs):
        self.kwargs = kwargs

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc, tb):
        return False


class TuningSessionTest(unittest.TestCase):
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

    def test_create_session_maps_mock_hardware_flag(self):
        session = create_session(mock_hardware=True)

        self.assertEqual(HARDWARE_MODE_MOCK, session.hardware_mode)
        self.assertTrue(session.mock_hardware)

    def test_missing_servo_pin_falls_back_to_listen_only(self):
        with patch.dict(os.environ, {}, clear=True):
            session = TuningSession(tuning_mode="motor")

        self.assertEqual(HARDWARE_MODE_LISTEN_ONLY, session.hardware_mode)
        self.assertFalse(session.motor_enabled)

    def test_audio_device_index_uses_valid_environment_value(self):
        with patch.dict(os.environ, {"AUDIO_DEVICE_INDEX": "7"}, clear=True):
            session = TuningSession(tuning_mode="listen_only")

        self.assertEqual(7, session.device_index)

    def test_audio_device_index_ignores_invalid_environment_value(self):
        with patch.dict(os.environ, {"AUDIO_DEVICE_INDEX": "not-an-int"}, clear=True):
            session = TuningSession(tuning_mode="listen_only")

        self.assertIsNone(session.device_index)

    def test_normalize_mode_accepts_aliases(self):
        session = TuningSession(tuning_mode="listen_only")

        self.assertEqual(HARDWARE_MODE_LISTEN_ONLY, session._normalize_mode("manual"))
        self.assertEqual("motor", session._normalize_mode("live"))
        self.assertEqual(HARDWARE_MODE_MOCK, session._normalize_mode("mock"))

    def test_normalize_mode_rejects_unknown_value(self):
        session = TuningSession(tuning_mode="listen_only")

        with self.assertRaises(ValueError):
            session._normalize_mode("banjo")

    def test_normalize_detection_maps_special_states(self):
        session = TuningSession(tuning_mode="listen_only")

        self.assertEqual(
            (None, "waiting_for_signal"),
            session._normalize_detection("confidence too low, play string", None),
        )
        self.assertEqual(
            (None, "out_of_range"),
            session._normalize_detection("input freq out of bounds", None),
        )
        self.assertEqual(("A2", "flat"), session._normalize_detection("A2", "flat"))

    def test_change_preset_rebuilds_tuner(self):
        session = TuningSession(tuning_mode="listen_only")
        new_notes = ["D4", "A3", "F3", "C3", "G2", "D2"]
        new_freqs = [293.66, 220.0, 174.61, 130.81, 98.0, 73.42]

        session.change_preset(new_notes, new_freqs)

        self.assertEqual(new_notes, session.tuning_notes)
        self.assertEqual(new_freqs, session.tuning_freqs)
        self.assertEqual(new_freqs, session.tuner.tuning_set_freq_ref)

    def test_start_updates_target_state_and_rebuilds_tuner_for_string(self):
        session = TuningSession(tuning_mode="listen_only")
        session.current_hz = 200.0
        session.confidence = 0.5
        session.detected_note = "old"
        session.tuning_result = "sharp"

        with patch.object(string_tuning.threading, "Thread", FakeThread):
            session.start(120.0, 4)

        self.assertEqual("tuning", session.status)
        self.assertEqual(120.0, session.target_hz)
        self.assertEqual(4, session.string_index)
        self.assertIsNone(session.current_hz)
        self.assertIsNone(session.confidence)
        self.assertIsNone(session.detected_note)
        self.assertIsNone(session.tuning_result)
        self.assertEqual(120.0, session.tuning_freqs[4])
        self.assertEqual(120.0, session.tuner.tuning_set_freq_ref[4])
        self.assertTrue(session._thread.started)
        self.assertEqual((4,), session._thread.args)

    def test_start_stops_previous_worker_before_replacing_it(self):
        session = TuningSession(tuning_mode="listen_only")
        existing_thread = Mock()
        existing_thread.is_alive.return_value = True
        session._thread = existing_thread

        with patch.object(string_tuning.threading, "Thread", FakeThread):
            session.start(110.0, 4)

        existing_thread.join.assert_called_once_with(timeout=1.0)
        self.assertEqual("tuning", session.status)

    def test_start_joins_previous_worker_outside_session_lock(self):
        session = TuningSession(tuning_mode="listen_only")

        class JoinChecksLock:
            def __init__(self, owner):
                self.owner = owner
                self.joined = False

            def is_alive(self):
                return True

            def join(self, timeout=None):
                self.owner.join_lock_state = self.owner._lock.locked()
                self.joined = True

        existing_thread = JoinChecksLock(session)
        session.join_lock_state = None
        session._thread = existing_thread

        with patch.object(string_tuning.threading, "Thread", FakeThread):
            session.start(110.0, 4)

        self.assertTrue(existing_thread.joined)
        self.assertFalse(session.join_lock_state)

    def test_start_rejects_invalid_string_index(self):
        session = TuningSession(tuning_mode="listen_only")

        with self.assertRaises(ValueError):
            session.start(110.0, 6)

    def test_stop_resets_runtime_state_and_joins_worker(self):
        session = TuningSession(tuning_mode="listen_only")
        worker = Mock()
        worker.is_alive.return_value = True
        session._thread = worker
        session.status = "tuning"
        session.string_index = 4
        session.detected_note = "A2"
        session.tuning_result = "in_tune"

        session.stop()

        worker.join.assert_called_once_with(timeout=1.0)
        self.assertEqual("idle", session.status)
        self.assertIsNone(session.string_index)
        self.assertIsNone(session.detected_note)
        self.assertIsNone(session.tuning_result)
        self.assertTrue(session._stop_event.is_set())

    def test_stop_joins_worker_outside_session_lock(self):
        session = TuningSession(tuning_mode="listen_only")

        class JoinChecksLock:
            def __init__(self, owner):
                self.owner = owner
                self.joined = False

            def is_alive(self):
                return True

            def join(self, timeout=None):
                self.owner.join_lock_state = self.owner._lock.locked()
                self.joined = True

        worker = JoinChecksLock(session)
        session.join_lock_state = None
        session._thread = worker
        session.status = "tuning"

        session.stop()

        self.assertTrue(worker.joined)
        self.assertFalse(session.join_lock_state)
        self.assertEqual("idle", session.status)

# test added by Mugdh- tests thread safety of start() and stop() methods
    def test_concurrent_starts_are_serialized_by_transition_lock(self):
        """Two threads calling start() must not interleave.

        We verify this by having the first start() block inside its
        join-gap (where _transition_lock is held) while the second
        start() attempts to acquire the same lock.  If the lock works,
        the second caller blocks until the first finishes completely.
        """
        session = TuningSession(tuning_mode="listen_only")
        # Track the order of lifecycle events across threads.
        call_order = []
        # A barrier that the first start()'s fake worker join() will
        # wait on, giving the second thread time to contend.
        barrier = threading.Barrier(2, timeout=3)

        class SlowJoinThread:
            """Fake thread whose join() blocks on a barrier."""
            def __init__(self, label):
                self.label = label

            def is_alive(self):
                return True

            def join(self, timeout=None):
                call_order.append(f"{self.label}_join_enter")
                # Signal the barrier so the second thread can proceed
                # and attempt its own start() call.
                barrier.wait()
                call_order.append(f"{self.label}_join_exit")

        # Pre-plant a slow-join thread so the first start() has
        # something to join, creating a gap for the race to occur.
        session._thread = SlowJoinThread("first")

        # Track which start() call completes last.
        results = {}

        def do_start(key, hz, idx):
            """Wrapper that catches exceptions and records completion."""
            try:
                with patch.object(string_tuning.threading, "Thread", FakeThread):
                    session.start(hz, idx)
                results[key] = session.target_hz
                call_order.append(f"{key}_done")
            except Exception as e:
                results[key] = e

        t1 = threading.Thread(target=do_start, args=("call_1", 110.0, 4))
        t2 = threading.Thread(target=do_start, args=("call_2", 220.0, 0))
        t1.start()
        # Wait at the barrier so we know t1 is inside its join gap
        # (holding _transition_lock) before launching t2.
        barrier.wait()
        t2.start()
        t1.join(timeout=3)
        t2.join(timeout=3)

        # call_1 must finish entirely before call_2 begins.
        self.assertIn("call_1_done", call_order)
        self.assertIn("call_2_done", call_order)
        idx_1 = call_order.index("call_1_done")
        idx_2 = call_order.index("call_2_done")
        self.assertLess(idx_1, idx_2,
            "Expected call_1 to complete before call_2, "
            f"but order was: {call_order}")

    def test_stop_holds_transition_lock_blocking_concurrent_start(self):
        """A stop() in progress must block a concurrent start().

        This ensures the transition lock is held during stop()'s join
        gap, so a concurrent start() cannot launch a new worker while
        the old one is still being torn down.
        """
        import threading as _threading

        session = TuningSession(tuning_mode="listen_only")
        call_order = []
        barrier = _threading.Barrier(2, timeout=3)

        class SlowJoinThread:
            """Fake thread whose join() blocks on a barrier.

            After the first join() completes the thread reports itself
            as dead so the subsequent start() call does not try to
            join it a second time.
            """
            def __init__(self):
                self._alive = True

            def is_alive(self):
                return self._alive

            def join(self, timeout=None):
                call_order.append("stop_join_enter")
                # Signal the barrier so the test thread can launch
                # a competing start() while we hold _transition_lock.
                barrier.wait()
                call_order.append("stop_join_exit")
                # Mark as dead so subsequent start() skips join.
                self._alive = False

        # Pre-plant a worker so stop() will call join().
        session._thread = SlowJoinThread()
        session.status = "tuning"

        def do_stop():
            session.stop()
            call_order.append("stop_done")

        def do_start():
            with patch.object(string_tuning.threading, "Thread", FakeThread):
                session.start(110.0, 4)
            call_order.append("start_done")

        t_stop = _threading.Thread(target=do_stop)
        t_start = _threading.Thread(target=do_start)
        t_stop.start()
        # Wait for stop() to reach its join gap (holding _transition_lock).
        barrier.wait()
        t_start.start()
        t_stop.join(timeout=3)
        t_start.join(timeout=3)

        # stop() must finish entirely before start() proceeds.
        self.assertIn("stop_done", call_order)
        self.assertIn("start_done", call_order)
        idx_stop = call_order.index("stop_done")
        idx_start = call_order.index("start_done")
        self.assertLess(idx_stop, idx_start,
            "Expected stop to complete before start, "
            f"but order was: {call_order}")

    def test_start_holds_transition_lock_during_join_gap(self):
        """Verify _transition_lock is held (not _lock) during join.

        This is the direct assertion that the transition lock is
        acquired before the join-gap and not released until after
        the new worker is launched.
        """
        session = TuningSession(tuning_mode="listen_only")

        class JoinChecksTransitionLock:
            """Fake thread that checks lock state during join()."""
            def __init__(self, owner):
                self.owner = owner

            def is_alive(self):
                return True

            def join(self, timeout=None):
                # _transition_lock should be held by the caller.
                self.owner._transition_lock_held = \
                    self.owner._transition_lock.locked()
                # _lock should NOT be held (allows worker to write status).
                self.owner._data_lock_held = \
                    self.owner._lock.locked()

        session._thread = JoinChecksTransitionLock(session)
        session._transition_lock_held = None
        session._data_lock_held = None

        with patch.object(string_tuning.threading, "Thread", FakeThread):
            session.start(110.0, 4)

        # The transition lock must have been held during the join gap.
        self.assertTrue(session._transition_lock_held,
            "_transition_lock was not held during thread join")
        # The data lock must NOT have been held (deadlock prevention).
        self.assertFalse(session._data_lock_held,
            "_lock was unexpectedly held during thread join")

    def test_status_exposes_detection_and_mode_fields(self):
        session = TuningSession(tuning_mode="listen_only")
        session.current_hz = 110.0
        session.target_hz = DEFAULT_TUNING_FREQS[4]
        session.confidence = 0.92
        session.string_index = 4
        session.detected_note = "A2"
        session.tuning_result = "in_tune"

        status = session.get_status()

        self.assertEqual(110.0, status["current_hz"])
        self.assertEqual(DEFAULT_TUNING_FREQS[4], status["target_hz"])
        self.assertEqual(0.92, status["confidence"])
        self.assertEqual(4, status["string_index"])
        self.assertEqual("A2", status["detected_note"])
        self.assertEqual("in_tune", status["tuning_result"])
        self.assertEqual(HARDWARE_MODE_LISTEN_ONLY, status["hardware_mode"])
        self.assertFalse(status["motor_enabled"])

    def test_audio_callback_slides_buffer_and_appends_new_samples(self):
        session = TuningSession(tuning_mode="listen_only")
        session.buffer = np.array([1.0, 2.0, 3.0, 4.0])
        indata = np.array([[8.0], [9.0]], dtype=np.float32)

        session._audio_callback(indata, frames=2, time=None, status=None)

        np.testing.assert_array_equal(np.array([3.0, 4.0, 8.0, 9.0]), session.buffer)

    def test_run_sets_error_when_live_mode_has_no_sounddevice(self):
        session = TuningSession(tuning_mode="listen_only")
        session.status = "tuning"

        with patch.object(string_tuning, "sd", None):
            session._run(4)

        self.assertEqual("error", session.status)

    def test_run_live_marks_done_and_calls_motor_control(self):
        session = TuningSession(tuning_mode="listen_only")
        session.target_hz = 110.0
        session.status = "tuning"
        session.buffer = np.ones(string_tuning.FRAME_SIZE)
        session.motor = Mock()

        fake_sd = Mock()
        fake_sd.InputStream.side_effect = lambda **kwargs: FakeInputStream(**kwargs)

        with patch.object(string_tuning, "sd", fake_sd), patch.object(
            string_tuning, "yin_pitch", return_value=(110.0, 0.95)
        ), patch.object(string_tuning, "IN_TUNE_DETECT", 2), patch.object(
            string_tuning.ty, "sleep", return_value=None
        ):
            session._run_live(4)

        self.assertEqual("done", session.status)
        self.assertEqual("A2", session.detected_note)
        self.assertEqual("in_tune", session.tuning_result)
        self.assertEqual(110.0, session.current_hz)
        session.motor.control_step.assert_called()
        desired_hz, measured_hz = session.motor.control_step.call_args[0]
        self.assertEqual(110.0, desired_hz)
        self.assertEqual(110.0, measured_hz)
        fake_sd.InputStream.assert_called_once()

    def test_run_mock_converges_to_done_without_hardware(self):
        session = TuningSession(tuning_mode="mock")
        session.target_hz = 110.0
        session.status = "tuning"

        with patch.object(string_tuning.np.random, "normal", return_value=0.0), patch.object(
            string_tuning, "IN_TUNE_DETECT", 2
        ), patch.object(string_tuning.ty, "sleep", return_value=None):
            session._run_mock(4)

        self.assertEqual("done", session.status)
        self.assertEqual("A2", session.detected_note)
        self.assertEqual("in_tune", session.tuning_result)
        self.assertGreater(session.current_hz, 100.0)


if __name__ == "__main__":
    unittest.main()
