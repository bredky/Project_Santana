"""Unit tests for TuningSession lifecycle, threading, and detection logic.

These tests verify:
  - Mode resolution from environment variables and explicit arguments.
  - Thread safety of start()/stop() via the two-lock model.
  - Serialization of concurrent lifecycle operations via _transition_lock.
  - Audio callback ring-buffer correctness.
  - End-to-end mock and live run-loop convergence.

All tests use listen_only or mock mode so no real audio hardware is needed.
Threading.Thread is patched with FakeThread to keep tests deterministic.
"""

import os
import sys
import threading
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

import numpy as np

# --- Import path setup ----------------------------------------------------
# When running via `python -m unittest` from the repo root the package is
# importable directly.  When running the file standalone (python test_*.py)
# the repo root must be added to sys.path first.  The try/except avoids
# duplicating the import list in a conftest by handling both cases inline.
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

# =====================================================================
# Test doubles
# =====================================================================

class FakeThread:
    """Drop-in replacement for threading.Thread used in deterministic tests.

    Captures constructor arguments (target, args, daemon) and tracks
    whether start() and join() were called.  Does NOT actually spawn a
    real thread, keeping tests fast and race-free.
    """

    def __init__(self, target=None, args=(), daemon=None, name=None, **kwargs):
        self.target = target
        self.args = args
        self.daemon = daemon
        self.name = name
        self.kwargs = kwargs
        self.started = False       # Set to True when start() is called.
        self.joined_with = None    # Stores the timeout passed to join().
        self._alive = True         # Becomes False after join().

    def start(self):
        """Record that start was called (does not run the target)."""
        self.started = True

    def is_alive(self):
        """Return whether the fake thread is still "alive"."""
        return self._alive

    def join(self, timeout=None):
        """Record the join and mark the thread as dead."""
        self.joined_with = timeout
        self._alive = False


class FakeInputStream:
    """No-op context manager that replaces sounddevice.InputStream.

    Used by tests that exercise _run_live without real audio hardware.
    Captures the keyword arguments passed to the constructor so the
    test can assert on device index, sample rate, etc.
    """

    def __init__(self, **kwargs):
        self.kwargs = kwargs

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc, tb):
        return False


# =====================================================================
# Test cases
# =====================================================================


class TuningSessionTest(unittest.TestCase):
    """Tests for TuningSession initialization, lifecycle, and detection."""

    # -----------------------------------------------------------------
    # Mode resolution / environment variable handling
    # -----------------------------------------------------------------

    def test_mock_motor_env_uses_listen_only_mode(self):
        """MOCK_MOTOR=true should produce listen-only mode (audio, no servo)."""
        with patch.dict(os.environ, {"MOCK_MOTOR": "true"}, clear=False):
            session = create_session()

        self.assertEqual(HARDWARE_MODE_LISTEN_ONLY, session.hardware_mode)
        self.assertFalse(session.motor_enabled)

    def test_mock_hardware_env_uses_mock_mode(self):
        """MOCK_HARDWARE=true should select fully-simulated mock mode."""
        with patch.dict(os.environ, {"MOCK_HARDWARE": "true"}, clear=False):
            session = create_session()

        self.assertEqual(HARDWARE_MODE_MOCK, session.hardware_mode)
        self.assertFalse(session.motor_enabled)

    def test_create_session_maps_mock_hardware_flag(self):
        """Legacy mock_hardware=True kwarg should map to mock mode."""
        session = create_session(mock_hardware=True)

        self.assertEqual(HARDWARE_MODE_MOCK, session.hardware_mode)
        self.assertTrue(session.mock_hardware)

    def test_missing_servo_pin_falls_back_to_listen_only(self):
        """Requesting motor mode without SERVO_GPIO_PIN should degrade gracefully."""
        with patch.dict(os.environ, {}, clear=True):
            session = TuningSession(tuning_mode="motor")

        self.assertEqual(HARDWARE_MODE_LISTEN_ONLY, session.hardware_mode)
        self.assertFalse(session.motor_enabled)

    def test_audio_device_index_uses_valid_environment_value(self):
        """A numeric AUDIO_DEVICE_INDEX env var should be parsed to int."""
        with patch.dict(os.environ, {"AUDIO_DEVICE_INDEX": "7"}, clear=True):
            session = TuningSession(tuning_mode="listen_only")

        self.assertEqual(7, session.device_index)

    def test_audio_device_index_ignores_invalid_environment_value(self):
        """A non-numeric AUDIO_DEVICE_INDEX should be silently ignored."""
        with patch.dict(os.environ, {"AUDIO_DEVICE_INDEX": "not-an-int"}, clear=True):
            session = TuningSession(tuning_mode="listen_only")

        self.assertIsNone(session.device_index)

    # -----------------------------------------------------------------
    # Mode normalization
    # -----------------------------------------------------------------

    def test_normalize_mode_accepts_aliases(self):
        """User-friendly synonyms (manual, live, mock) should resolve correctly."""
        session = TuningSession(tuning_mode="listen_only")

        self.assertEqual(HARDWARE_MODE_LISTEN_ONLY, session._normalize_mode("manual"))
        self.assertEqual("motor", session._normalize_mode("live"))
        self.assertEqual(HARDWARE_MODE_MOCK, session._normalize_mode("mock"))

    def test_normalize_mode_rejects_unknown_value(self):
        """Unknown mode strings should raise ValueError."""
        session = TuningSession(tuning_mode="listen_only")

        with self.assertRaises(ValueError):
            session._normalize_mode("banjo")

    # -----------------------------------------------------------------
    # Detection normalization and preset management
    # -----------------------------------------------------------------

    def test_normalize_detection_maps_special_states(self):
        """FreqToNote error strings should map to machine-friendly statuses."""
        session = TuningSession(tuning_mode="listen_only")

        # Low confidence → waiting_for_signal.
        self.assertEqual(
            (None, "waiting_for_signal"),
            session._normalize_detection("confidence too low, play string", None),
        )
        # Out of range → out_of_range.
        self.assertEqual(
            (None, "out_of_range"),
            session._normalize_detection("input freq out of bounds", None),
        )
        # Valid result passes through unchanged.
        self.assertEqual(("A2", "flat"), session._normalize_detection("A2", "flat"))

    def test_change_preset_rebuilds_tuner(self):
        """Changing the preset should update both the freq list and the tuner."""
        session = TuningSession(tuning_mode="listen_only")
        new_notes = ["D4", "A3", "F3", "C3", "G2", "D2"]
        new_freqs = [293.66, 220.0, 174.61, 130.81, 98.0, 73.42]

        session.change_preset(new_notes, new_freqs)

        self.assertEqual(new_notes, session.tuning_notes)
        self.assertEqual(new_freqs, session.tuning_freqs)
        # The FreqToNote tuner must be rebuilt with the new freqs.
        self.assertEqual(new_freqs, session.tuner.tuning_set_freq_ref)

    # -----------------------------------------------------------------
    # start() lifecycle
    # -----------------------------------------------------------------

    def test_start_updates_target_state_and_rebuilds_tuner_for_string(self):
        """start() should clear stale detection, set target, and rebuild tuner."""
        session = TuningSession(tuning_mode="listen_only")
        # Pre-populate stale values that start() must clear.
        session.current_hz = 200.0
        session.confidence = 0.5
        session.detected_note = "old"
        session.tuning_result = "sharp"

        with patch.object(string_tuning.threading, "Thread", FakeThread):
            session.start(120.0, 4)

        # Status must be "tuning" and target fields set.
        self.assertEqual("tuning", session.status)
        self.assertEqual(120.0, session.target_hz)
        self.assertEqual(4, session.string_index)
        # All transient detection fields must be reset to None.
        self.assertIsNone(session.current_hz)
        self.assertIsNone(session.confidence)
        self.assertIsNone(session.detected_note)
        self.assertIsNone(session.tuning_result)
        # The tuner's frequency for the target string must match.
        self.assertEqual(120.0, session.tuning_freqs[4])
        self.assertEqual(120.0, session.tuner.tuning_set_freq_ref[4])
        # The FakeThread must have been started with the correct args.
        self.assertTrue(session._thread.started)
        self.assertEqual((4,), session._thread.args)

    def test_start_stops_previous_worker_before_replacing_it(self):
        """If a worker is already running, start() must join it before launching a new one."""
        session = TuningSession(tuning_mode="listen_only")
        # Simulate an existing live worker thread.
        existing_thread = Mock()
        existing_thread.is_alive.return_value = True
        session._thread = existing_thread

        with patch.object(string_tuning.threading, "Thread", FakeThread):
            session.start(110.0, 4)

        # The old thread must have been joined before the new one started.
        existing_thread.join.assert_called_once_with(timeout=1.0)
        self.assertEqual("tuning", session.status)

    def test_start_joins_previous_worker_outside_session_lock(self):
        """join() must happen OUTSIDE _lock to prevent deadlock.

        The worker thread may need _lock to write its final status.
        If start() held _lock during join(), it would deadlock.
        This test uses a custom fake that inspects _lock.locked()
        at the moment join() is called.
        """
        session = TuningSession(tuning_mode="listen_only")

        class JoinChecksLock:
            """Fake thread that records whether _lock was held during join."""
            def __init__(self, owner):
                self.owner = owner
                self.joined = False

            def is_alive(self):
                return True

            def join(self, timeout=None):
                # Record the lock state at the exact moment of join.
                self.owner.join_lock_state = self.owner._lock.locked()
                self.joined = True

        existing_thread = JoinChecksLock(session)
        session.join_lock_state = None  # Will be set by the fake's join().
        session._thread = existing_thread

        with patch.object(string_tuning.threading, "Thread", FakeThread):
            session.start(110.0, 4)

        self.assertTrue(existing_thread.joined)
        # _lock must NOT have been held during join (False = not locked).
        self.assertFalse(session.join_lock_state)

    def test_start_rejects_invalid_string_index(self):
        """start() with an out-of-range string index should raise ValueError."""
        session = TuningSession(tuning_mode="listen_only")

        with self.assertRaises(ValueError):
            session.start(110.0, 6)  # Only indices 0-5 are valid.

    # -----------------------------------------------------------------
    # stop() lifecycle
    # -----------------------------------------------------------------

    def test_stop_resets_runtime_state_and_joins_worker(self):
        """stop() must join the worker and clear transient detection state."""
        session = TuningSession(tuning_mode="listen_only")
        worker = Mock()
        worker.is_alive.return_value = True
        session._thread = worker
        # Simulate an active tuning session.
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
        # The stop event must be set so the worker knows to exit.
        self.assertTrue(session._stop_event.is_set())

    def test_stop_joins_worker_outside_session_lock(self):
        """Same as the start() lock test — join must NOT hold _lock."""
        session = TuningSession(tuning_mode="listen_only")

        class JoinChecksLock:
            """Records _lock.locked() state during join()."""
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

    # -----------------------------------------------------------------
    # Transition lock (reentrance guard) tests
    # -----------------------------------------------------------------

# These tests verify the _transition_lock added to prevent the TOCTOU
# race between the two `with self._lock:` blocks inside start()/stop().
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
        # Events coordinate the three participants (main, t_stop, t_start).
        # stop_entered  – fires when t_stop is running, before session.stop().
        # join_entered  – fires when stop()'s join() is reached (lock held).
        # join_may_finish – main releases this to let join() complete.
        stop_entered = _threading.Event()
        join_entered = _threading.Event()
        join_may_finish = _threading.Event()

        class SlowJoinThread:
            """Fake thread whose join() blocks until released.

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
                # Signal the main thread that we are inside join
                # (stop() is holding _transition_lock at this point).
                join_entered.set()
                # Block until the main thread releases us.
                join_may_finish.wait(timeout=10)
                call_order.append("stop_join_exit")
                # Mark as dead so subsequent start() skips join.
                self._alive = False

        # Pre-plant a worker so stop() will call join().
        session._thread = SlowJoinThread()
        session.status = "tuning"

        def do_stop():
            stop_entered.set()
            session.stop()
            call_order.append("stop_done")

        def do_start():
            with patch.object(string_tuning.threading, "Thread", FakeThread):
                session.start(110.0, 4)
            call_order.append("start_done")

        t_stop = _threading.Thread(target=do_stop)
        t_start = _threading.Thread(target=do_start)
        t_stop.start()
        # First, confirm the stop thread is actually running.
        self.assertTrue(stop_entered.wait(timeout=10),
            "t_stop thread was never scheduled")
        # Now wait for stop() to reach the join gap.
        self.assertTrue(join_entered.wait(timeout=10),
            "stop() never reached SlowJoinThread.join()")
        # Now stop() is blocked inside join() while holding
        # _transition_lock.  Launch start() — it should block.
        t_start.start()
        # Let the join() finish so stop() can complete.
        join_may_finish.set()
        t_stop.join(timeout=10)
        t_start.join(timeout=10)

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

    # -----------------------------------------------------------------
    # get_status() snapshot
    # -----------------------------------------------------------------

    def test_status_exposes_detection_and_mode_fields(self):
        """get_status() should return a complete dict of session state."""
        session = TuningSession(tuning_mode="listen_only")
        # Pre-populate all fields so we can verify the snapshot.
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

    # -----------------------------------------------------------------
    # Audio callback buffer logic
    # -----------------------------------------------------------------

    def test_audio_callback_slides_buffer_and_appends_new_samples(self):
        """The ring buffer should shift left and append incoming samples."""
        session = TuningSession(tuning_mode="listen_only")
        # Use a small buffer (4 samples) for easy verification.
        session.buffer = np.array([1.0, 2.0, 3.0, 4.0])
        # Simulate receiving 2 new mono samples from sounddevice.
        indata = np.array([[8.0], [9.0]], dtype=np.float32)

        session._audio_callback(indata, _frames=2, _time=None, _status=None)

        # Buffer should slide left by 2 and append [8, 9].
        np.testing.assert_array_equal(np.array([3.0, 4.0, 8.0, 9.0]), session.buffer)

    # -----------------------------------------------------------------
    # Error handling
    # -----------------------------------------------------------------

    def test_run_sets_error_when_live_mode_has_no_sounddevice(self):
        """_run() should set status='error' when sounddevice is unavailable."""
        session = TuningSession(tuning_mode="listen_only")
        session.status = "tuning"

        # Simulate sounddevice not being installed.
        with patch.object(string_tuning, "sd", None):
            session._run(4)

        self.assertEqual("error", session.status)

    # -----------------------------------------------------------------
    # End-to-end run loops
    # -----------------------------------------------------------------

    def test_run_live_marks_done_and_calls_motor_control(self):
        """_run_live() should converge to 'done' and drive the motor.

        Patches:
          - sounddevice.InputStream → FakeInputStream (no real audio)
          - yin_pitch → returns (110.0, 0.95) every frame
          - IN_TUNE_DETECT → 2 (finish quickly)
          - time.sleep → no-op (skip real delays)
        """
        session = TuningSession(tuning_mode="listen_only")
        session.target_hz = 110.0
        session.status = "tuning"
        # Fill the buffer with non-zero data so RMS > 0.01.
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

        # Session should have converged to done with correct detection.
        self.assertEqual("done", session.status)
        self.assertEqual("A2", session.detected_note)
        self.assertEqual("in_tune", session.tuning_result)
        self.assertEqual(110.0, session.current_hz)
        # Motor must have been called at least once.
        session.motor.control_step.assert_called()
        desired_hz, measured_hz = session.motor.control_step.call_args[0]
        self.assertEqual(110.0, desired_hz)
        self.assertEqual(110.0, measured_hz)
        # InputStream should have been opened exactly once.
        fake_sd.InputStream.assert_called_once()

    def test_run_mock_converges_to_done_without_hardware(self):
        """_run_mock() should converge deterministically with zero noise."""
        session = TuningSession(tuning_mode="mock")
        session.target_hz = 110.0
        session.status = "tuning"

        # Patch noise to zero for deterministic convergence.
        with patch.object(string_tuning.np.random, "normal", return_value=0.0), patch.object(
            string_tuning, "IN_TUNE_DETECT", 2
        ), patch.object(string_tuning.ty, "sleep", return_value=None):
            session._run_mock(4)

        self.assertEqual("done", session.status)
        self.assertEqual("A2", session.detected_note)
        self.assertEqual("in_tune", session.tuning_result)
        # Simulated frequency should have converged close to 110 Hz.
        self.assertGreater(session.current_hz, 100.0)


if __name__ == "__main__":
    unittest.main()
