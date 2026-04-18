"""Session orchestration for audio-driven string tuning.

This module coordinates the API-facing tuning session state with the lower-
level pitch detection and optional motor control components. The core flow is:
1. Resolve which runtime mode to use.
2. Maintain thread-safe session state for the API.
3. Run either the live audio loop or a deterministic mock loop.
"""

import os
import threading
import time as ty
from typing import List, Optional

import numpy as np

try:
    import sounddevice as sd
except Exception:
    sd = None

try:
    from .pwm_motor import PWMMotor
except Exception:
    try:
        from pwm_motor import PWMMotor
    except Exception:
        PWMMotor = None

try:
    from .yin_pitch import yin_pitch
    from .FreqToNote import FreqToNote
except ImportError:
    from yin_pitch import yin_pitch
    from FreqToNote import FreqToNote

SAMPLE_RATE = 44100
FRAME_SIZE = 4096
HOP_SIZE = 1024
IN_TUNE_DETECT = 10
SLEEP_MULTIPLIER = 1
LOWER_HZ_BOUND = 60
UPPER_HZ_BOUND = 400

DEFAULT_TUNING_NOTES = ["E4", "B3", "G3", "D3", "A2", "E2"]
DEFAULT_TUNING_FREQS = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]
HARDWARE_MODE_MOCK = "mock"
HARDWARE_MODE_MOTOR = "motor"
HARDWARE_MODE_LISTEN_ONLY = "listen_only"


class TuningSession:
    """Manage one end-to-end tuning session.

    A session owns the active tuning preset, the worker thread that performs
    pitch detection, and the status fields returned to the API. Hardware is
    optional, so the same object supports motor mode, listen-only mode, and a
    mock mode used for local development and unit tests.
    """

    def __init__(
        self,
        tuning_notes: Optional[List[str]] = None,
        tuning_freqs: Optional[List[float]] = None,
        device_index: Optional[int] = None,
        tuning_mode: Optional[str] = None,
    ):
        self.tuning_notes = tuning_notes or DEFAULT_TUNING_NOTES
        self.tuning_freqs = tuning_freqs or DEFAULT_TUNING_FREQS
        env_device = os.getenv("AUDIO_DEVICE_INDEX")
        if device_index is None and env_device is not None:
            try:
                self.device_index = int(env_device)
            except ValueError:
                self.device_index = None
        else:
            self.device_index = device_index
        requested_mode = self._resolve_requested_mode(tuning_mode)
        self.mock_hardware = requested_mode == HARDWARE_MODE_MOCK

        self.tuner = FreqToNote(self.tuning_notes, self.tuning_freqs)
        self.motor = None
        self.motor_enabled = False
        self.hardware_mode = HARDWARE_MODE_MOCK if self.mock_hardware else HARDWARE_MODE_LISTEN_ONLY
        if requested_mode == HARDWARE_MODE_MOTOR and PWMMotor is not None:
            gpio_pin = os.getenv("SERVO_GPIO_PIN")
            if gpio_pin:
                kp = float(os.getenv("PID_KP", "0.5"))
                ki = float(os.getenv("PID_KI", "0.1"))
                kd = float(os.getenv("PID_KD", "0.05"))
                try:
                    self.motor = PWMMotor(int(gpio_pin), kp, ki, kd)
                    self.motor_enabled = self.motor is not None
                except Exception:
                    self.motor = None
                    self.motor_enabled = False
        if self.motor_enabled:
            self.hardware_mode = HARDWARE_MODE_MOTOR
        self.buffer = np.zeros(FRAME_SIZE)
        self.status = "idle"
        self.current_hz: Optional[float] = None
        self.target_hz: Optional[float] = None
        self.confidence: Optional[float] = None
        self.detected_note: Optional[str] = None
        self.tuning_result: Optional[str] = None
        self._thread: Optional[threading.Thread] = None
        self._stop_event = threading.Event()
        self._lock = threading.Lock()
        # Coarse-grained lock that serializes entire start() and stop()
        # lifecycle operations.  This prevents a TOCTOU race where two
        # concurrent callers both capture the same prior worker thread
        # reference, join it, and then each launch a new worker.
        # _lock (above) remains the fine-grained data lock used by
        # get_status(), _update_detection(), and other fast paths.
        self._transition_lock = threading.Lock()
        self.string_index: Optional[int] = None

    def _resolve_requested_mode(self, tuning_mode: Optional[str]) -> str:
        """Choose the effective runtime mode from input and environment flags."""
        if tuning_mode is not None:
            return self._normalize_mode(tuning_mode)
        env_mode = os.getenv("TUNING_MODE")
        if env_mode:
            return self._normalize_mode(env_mode)
        if os.getenv("MOCK_HARDWARE", "false").lower() == "true":
            return HARDWARE_MODE_MOCK
        if os.getenv("MOCK_MOTOR", "false").lower() == "true":
            return HARDWARE_MODE_LISTEN_ONLY
        return HARDWARE_MODE_MOTOR

    def _normalize_mode(self, raw_mode: str) -> str:
        """Collapse supported external aliases into the internal mode set."""
        mode = raw_mode.strip().lower()
        aliases = {
            HARDWARE_MODE_MOCK: HARDWARE_MODE_MOCK,
            "live": HARDWARE_MODE_MOTOR,
            "full": HARDWARE_MODE_MOTOR,
            HARDWARE_MODE_MOTOR: HARDWARE_MODE_MOTOR,
            "adc_only": HARDWARE_MODE_LISTEN_ONLY,
            "detect_only": HARDWARE_MODE_LISTEN_ONLY,
            "manual": HARDWARE_MODE_LISTEN_ONLY,
            "monitor": HARDWARE_MODE_LISTEN_ONLY,
            HARDWARE_MODE_LISTEN_ONLY: HARDWARE_MODE_LISTEN_ONLY,
        }
        if mode not in aliases:
            raise ValueError(
                "tuning_mode must be one of mock, motor, or listen_only"
            )
        return aliases[mode]

    def _normalize_detection(self, note: Optional[str], result: Optional[str]):
        """Map low-level tuner output onto stable API status values."""
        if result in {"flat", "sharp", "in_tune"}:
            return note, result
        if note == "confidence too low, play string":
            return None, "waiting_for_signal"
        if note == "input freq out of bounds":
            return None, "out_of_range"
        return None, None

    def _update_detection(
        self,
        freq: float,
        confidence: float,
        note: Optional[str],
        result: Optional[str],
    ):
        detected_note, tuning_result = self._normalize_detection(note, result)
        with self._lock:
            self.current_hz = freq
            self.confidence = confidence
            self.detected_note = detected_note
            self.tuning_result = tuning_result

    def change_preset(self, tuning_notes: List[str], tuning_freqs: List[float]):
        """Replace the active preset without creating a new session object."""
        with self._lock:
            self.tuning_notes = tuning_notes
            self.tuning_freqs = tuning_freqs
            self.tuner = FreqToNote(tuning_notes, tuning_freqs)

    def start(self, target_hz: float, string_index: int):
        """Start a worker for the requested string, replacing any prior worker."""
        if string_index < 0 or string_index >= len(self.tuning_notes):
            raise ValueError("string_index out of range (expected 0-5)")
        # Acquire the transition lock for the entire start lifecycle.
        # This guarantees that only one start() or stop() can be in
        # progress at a time, closing the TOCTOU window between the
        # "signal old worker" and "launch new worker" steps.
        with self._transition_lock:
            prior_thread = None
            with self._lock:
                # Stop any existing session first.
                if self._thread and self._thread.is_alive():
                    self._stop_event.set()
                    prior_thread = self._thread

            # Join outside _lock so the worker can still acquire _lock
            # to write its final status before terminating.
            if prior_thread is not None:
                prior_thread.join(timeout=1.0)

            with self._lock:
                self._stop_event.clear()
                self.target_hz = target_hz
                self.string_index = string_index
                self.current_hz = None
                self.confidence = None
                self.detected_note = None
                self.tuning_result = None
                # Refresh the tuner with the requested target for this string to
                # keep tolerance math aligned with the target_hz provided by the API.
                updated_freqs = list(self.tuning_freqs)
                if 0 <= string_index < len(updated_freqs):
                    updated_freqs[string_index] = target_hz
                    self.tuning_freqs = updated_freqs
                    self.tuner = FreqToNote(self.tuning_notes, updated_freqs)
                self.status = "tuning"
                self._thread = threading.Thread(
                    target=self._run, args=(string_index,), daemon=True
                )
                self._thread.start()

    def stop(self):
        """Stop the worker and clear transient detection state."""
        # Acquire the transition lock so a concurrent start() cannot
        # interleave between our "signal stop" and "reset state" steps.
        with self._transition_lock:
            worker = None
            with self._lock:
                self._stop_event.set()
                if self._thread and self._thread.is_alive():
                    worker = self._thread

            # Join outside _lock so the worker can still write its
            # final status update before it exits.
            if worker is not None:
                worker.join(timeout=1.0)

            with self._lock:
                self.status = "idle"
                self.string_index = None
                self.detected_note = None
                self.tuning_result = None

    def get_status(self):
        """Return the API-facing snapshot of the current session state."""
        with self._lock:
            return {
                "state": self.status,
                "current_hz": self.current_hz,
                "target_hz": self.target_hz,
                "confidence": self.confidence,
                "string_index": self.string_index,
                "detected_note": self.detected_note,
                "tuning_result": self.tuning_result,
                "hardware_mode": self.hardware_mode,
                "motor_enabled": self.motor_enabled,
            }

    def _audio_callback(self, indata, frames, time, status):
        new_samples = indata[:, 0]
        n = len(new_samples)
        # Maintain a rolling analysis window for the YIN pitch detector.
        self.buffer[:-n] = self.buffer[n:]
        self.buffer[-n:] = new_samples

    def _run(self, string_index: int):
        """Dispatch to the active runtime loop and collapse failures to status."""
        try:
            if self.mock_hardware:
                self._run_mock(string_index)
            else:
                if sd is None:
                    raise RuntimeError("sounddevice is required for live input modes")
                self._run_live(string_index)
        except Exception:
            # Avoid crashing the process; surface an error state instead.
            with self._lock:
                self.status = "error"
        finally:
            if not self._stop_event.is_set() and self.status == "tuning":
                with self._lock:
                    self.status = "done"

    def _run_live(self, string_index: int):
        """Read microphone frames until the target string is stable in tune."""
        in_tunes = 0
        with sd.InputStream(
            device=self.device_index,
            samplerate=SAMPLE_RATE,
            channels=1,
            blocksize=HOP_SIZE,
            dtype="float32",
            callback=self._audio_callback,
        ):
            while in_tunes < IN_TUNE_DETECT and not self._stop_event.is_set():
                frame = self.buffer.copy()
                rms = np.sqrt(np.mean(frame ** 2))
                # Ignore near-silent frames so noise does not produce spurious
                # pitch updates or unnecessary motor movement.
                if rms > 0.01:
                    freq, conf = yin_pitch(
                        frame, SAMPLE_RATE, LOWER_HZ_BOUND, UPPER_HZ_BOUND
                    )
                    if freq is not None and conf is not None:
                        if self.motor is not None:
                            desired = self.target_hz or self.tuning_freqs[string_index]
                            self.motor.control_step(desired, freq)
                        note, result = self.tuner.note_tuned(freq, string_index, conf)
                        self._update_detection(freq, conf, note, result)
                        # Require repeated in-tune detections before declaring
                        # success so one noisy frame does not finish the session.
                        if result == "in_tune":
                            in_tunes += 1
                        elif in_tunes > 0:
                            in_tunes -= 1
                ty.sleep((HOP_SIZE / SAMPLE_RATE) * SLEEP_MULTIPLIER)
        # Mark completion state if we exited the loop naturally.
        with self._lock:
            if not self._stop_event.is_set():
                self.status = "done"

    def _run_mock(self, string_index: int):
        """Simulate convergence toward target_hz for dev/testing without hardware."""
        in_tunes = 0
        simulated_freq = (self.target_hz or 100.0) * 0.7
        while in_tunes < IN_TUNE_DETECT and not self._stop_event.is_set():
            # Nudge toward target with a bit of noise.
            simulated_freq += (self.target_hz - simulated_freq) * 0.25
            simulated_freq += np.random.normal(0, 0.3)
            conf = 0.95
            note, result = self.tuner.note_tuned(simulated_freq, string_index, conf)
            self._update_detection(simulated_freq, conf, note, result)
            if result == "in_tune":
                in_tunes += 1
            elif in_tunes > 0:
                in_tunes -= 1
            ty.sleep(0.05)
        with self._lock:
            if not self._stop_event.is_set():
                self.status = "done"


# Convenience factory for legacy callers (kept non-breaking name)
def create_session(
    mock_hardware: Optional[bool] = None,
    device_index: Optional[int] = None,
    tuning_mode: Optional[str] = None,
):
    requested_mode = tuning_mode
    if requested_mode is None and mock_hardware is True:
        requested_mode = HARDWARE_MODE_MOCK
    return TuningSession(
        device_index=device_index,
        tuning_mode=requested_mode,
    )
