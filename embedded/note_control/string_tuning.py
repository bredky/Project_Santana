"""Tuning session orchestration used by the FastAPI layer."""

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
SLEEP_MULTIPLIER = 5.0
LOWER_HZ_BOUND = 60
UPPER_HZ_BOUND = 400

DEFAULT_TUNING_NOTES = ["E4", "B3", "G3", "D3", "A2", "E2"]
DEFAULT_TUNING_FREQS = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]


class TuningSession:
    """Manage a single tuning session with optional mock hardware."""

    def __init__(
        self,
        tuning_notes: Optional[List[str]] = None,
        tuning_freqs: Optional[List[float]] = None,
        device_index: Optional[int] = None,
        mock_hardware: Optional[bool] = None,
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
        # Allow env override; default to False unless explicitly set true.
        self.mock_hardware = (
            mock_hardware
            if mock_hardware is not None
            else os.getenv("MOCK_HARDWARE", "false").lower() == "true"
        )

        self.tuner = FreqToNote(self.tuning_notes, self.tuning_freqs)
        self.motor = None
        if not self.mock_hardware and PWMMotor is not None:
            gpio_pin = os.getenv("SERVO_GPIO_PIN")
            if gpio_pin:
                kp = float(os.getenv("PID_KP", "0.5"))
                ki = float(os.getenv("PID_KI", "0.1"))
                kd = float(os.getenv("PID_KD", "0.05"))
                try:
                    self.motor = PWMMotor(int(gpio_pin), kp, ki, kd)
                except Exception:
                    self.motor = None
        self.buffer = np.zeros(FRAME_SIZE)
        self.status = "idle"
        self.current_hz: Optional[float] = None
        self.target_hz: Optional[float] = None
        self.confidence: Optional[float] = None
        self._thread: Optional[threading.Thread] = None
        self._stop_event = threading.Event()
        self._lock = threading.Lock()
        self.string_index: Optional[int] = None

    def change_preset(self, tuning_notes: List[str], tuning_freqs: List[float]):
        with self._lock:
            self.tuning_notes = tuning_notes
            self.tuning_freqs = tuning_freqs
            self.tuner = FreqToNote(tuning_notes, tuning_freqs)

    def start(self, target_hz: float, string_index: int):
        if string_index < 0 or string_index >= len(self.tuning_notes):
            raise ValueError("string_index out of range (expected 0-5)")
        with self._lock:
            # Stop any existing session first.
            if self._thread and self._thread.is_alive():
                self._stop_event.set()
                self._thread.join(timeout=1.0)

            self._stop_event.clear()
            self.target_hz = target_hz
            self.string_index = string_index
            self.current_hz = None
            self.confidence = None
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
        with self._lock:
            self._stop_event.set()
            if self._thread and self._thread.is_alive():
                self._thread.join(timeout=1.0)
            self.status = "idle"
            self.string_index = None

    def get_status(self):
        with self._lock:
            return {
                "state": self.status,
                "current_hz": self.current_hz,
                "target_hz": self.target_hz,
                "confidence": self.confidence,
                "string_index": self.string_index,
            }

    def _audio_callback(self, indata, frames, time, status):
        new_samples = indata[:, 0]
        n = len(new_samples)
        # slide circular buffer left by n samples
        self.buffer[:-n] = self.buffer[n:]
        # append newest audio at the tail
        self.buffer[-n:] = new_samples

    def _run(self, string_index: int):
        try:
            if self.mock_hardware or sd is None:
                self._run_mock(string_index)
            else:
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
                if rms > 0.01:
                    freq, conf = yin_pitch(
                        frame, SAMPLE_RATE, LOWER_HZ_BOUND, UPPER_HZ_BOUND
                    )
                    if freq is not None and conf is not None:
                        if self.motor is not None:
                            desired = self.target_hz or self.tuning_freqs[string_index]
                            self.motor.control_step(desired, freq)
                        note, result = self.tuner.note_tuned(freq, string_index, conf)
                        with self._lock:
                            self.current_hz = freq
                            self.confidence = conf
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
            _, result = self.tuner.note_tuned(simulated_freq, string_index, conf)
            with self._lock:
                self.current_hz = simulated_freq
                self.confidence = conf
            if result == "in_tune":
                in_tunes += 1
            elif in_tunes > 0:
                in_tunes -= 1
            ty.sleep(0.05)
        with self._lock:
            if not self._stop_event.is_set():
                self.status = "done"


# Convenience factory for legacy callers (kept non-breaking name)
def create_session(mock_hardware: Optional[bool] = None, device_index: Optional[int] = None):
    return TuningSession(device_index=device_index, mock_hardware=mock_hardware)
