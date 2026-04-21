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

# --- Conditional imports --------------------------------------------------
# sounddevice is only available on hardware with an audio interface.
# When running tests or dev machines without a mic, sd is set to None and
# the code falls back to mock mode instead of crashing at import time.
try:
    import sounddevice as sd
except Exception:
    sd = None

# PWMMotor wraps the PCA9685 I2C PWM driver.  It is only importable on a
# Raspberry Pi with the required I2C libraries installed.  On dev machines
# PWMMotor is None and the session simply skips motor output.
try:
    from .pwm_motor import PWMMotor
except Exception:
    try:
        from pwm_motor import PWMMotor
    except Exception:
        PWMMotor = None

# yin_pitch and FreqToNote are local modules with no hardware dependency.
# The relative import path is tried first (when running as a package),
# then the bare name (when running a file directly during development).
try:
    from .yin_pitch import yin_pitch
    from .FreqToNote import FreqToNote
except ImportError:
    from yin_pitch import yin_pitch
    from FreqToNote import FreqToNote

# --- Audio / pitch-detection constants ------------------------------------
SAMPLE_RATE = 44100          # CD-quality sample rate expected by YIN.
FRAME_SIZE = 4096            # Rolling buffer length fed to the YIN estimator.
HOP_SIZE = 1024              # Samples between successive pitch estimates.
IN_TUNE_DETECT = 5          # Consecutive in-tune frames needed before "done".
SLEEP_MULTIPLIER = 1         # Scale factor on the inter-frame sleep duration.
LOWER_HZ_BOUND = 60          # YIN lower frequency limit (below low-E2 ~82 Hz).
UPPER_HZ_BOUND = 400         # YIN upper frequency limit (above high-E4 ~330 Hz).

# Standard guitar tuning, ordered high-E to low-E (string indices 0-5).
DEFAULT_TUNING_NOTES = ["E4", "B3", "G3", "D3", "A2", "E2"]
DEFAULT_TUNING_FREQS = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]

# Runtime mode identifiers — determine which hardware is active.
HARDWARE_MODE_MOCK = "mock"             # No hardware; simulated convergence.
HARDWARE_MODE_MOTOR = "motor"           # Live audio + PID-controlled servo.
HARDWARE_MODE_LISTEN_ONLY = "listen_only"  # Live audio, no motor output.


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
        # --- Preset: note names and their target frequencies ---------------
        self.tuning_notes = tuning_notes or DEFAULT_TUNING_NOTES
        self.tuning_freqs = tuning_freqs or DEFAULT_TUNING_FREQS

        # --- Audio device selection ----------------------------------------
        # An explicit device_index takes precedence; otherwise fall back to
        # the AUDIO_DEVICE_INDEX env var.  Invalid env values are silently
        # ignored so the system can still start in mock mode.
        env_device = os.getenv("AUDIO_DEVICE_INDEX")
        if device_index is None and env_device is not None:
            try:
                self.device_index = int(env_device)
            except ValueError:
                self.device_index = None
        else:
            self.device_index = device_index

        # --- Mode resolution -----------------------------------------------
        # Determine whether we run with real hardware (motor + audio),
        # audio-only (listen_only), or fully simulated (mock).
        requested_mode = self._resolve_requested_mode(tuning_mode)
        self.mock_hardware = requested_mode == HARDWARE_MODE_MOCK

        # --- Pitch-comparison engine and optional motor ---------------------
        self.tuner = FreqToNote(self.tuning_notes, self.tuning_freqs)
        self.motor = None
        self.motor_enabled = False
        # Start with listen-only; upgrade to motor mode only if the driver
        # initializes successfully below.
        self.hardware_mode = HARDWARE_MODE_MOCK if self.mock_hardware else HARDWARE_MODE_LISTEN_ONLY
        if requested_mode == HARDWARE_MODE_MOTOR and PWMMotor is not None:
            gpio_pin = os.getenv("SERVO_GPIO_PIN")
            if gpio_pin:
                # PID gains are configured via environment to allow tuning
                # without redeploying the code.
                kp = float(os.getenv("PID_KP", "0.5"))
                ki = float(os.getenv("PID_KI", "0.1"))
                kd = float(os.getenv("PID_KD", "0.05"))
                try:
                    self.motor = PWMMotor(int(gpio_pin), kp, ki, kd)
                    self.motor_enabled = self.motor is not None
                except Exception:
                    # PWM init can fail if I2C bus is unavailable; degrade
                    # gracefully to listen-only mode.
                    self.motor = None
                    self.motor_enabled = False

        if self.motor_enabled:
            self.hardware_mode = HARDWARE_MODE_MOTOR

        # --- Rolling audio buffer for YIN pitch detection ------------------
        self.buffer = np.zeros(FRAME_SIZE)

        # --- API-visible session state -------------------------------------
        self.status = "idle"                          # idle | tuning | done | error
        self.current_hz: Optional[float] = None       # last detected frequency
        self.target_hz: Optional[float] = None        # desired target frequency
        self.confidence: Optional[float] = None       # YIN confidence (0-1)
        self.detected_note: Optional[str] = None      # note name, e.g. "A2"
        self.tuning_result: Optional[str] = None      # flat | sharp | in_tune

        # --- Threading primitives ------------------------------------------
        # _thread:       the active worker running _run_live or _run_mock.
        # _stop_event:   cooperative cancellation flag checked by the worker.
        # _lock:         fine-grained data lock protecting the fields above
        #                so get_status() and _update_detection() never see
        #                a half-written snapshot.
        # _transition_lock: coarse-grained lifecycle lock that serializes
        #                entire start() and stop() operations.  This closes
        #                the TOCTOU window between "signal old worker" and
        #                "launch new worker" — without it, two concurrent
        #                start() calls could both capture the same prior
        #                worker, join it, and each launch a new thread.
        self._thread: Optional[threading.Thread] = None
        self._stop_event = threading.Event()
        self._lock = threading.Lock()
        self._transition_lock = threading.Lock()
        self.string_index: Optional[int] = None

    def _resolve_requested_mode(self, tuning_mode: Optional[str]) -> str:
        """Choose the effective runtime mode from input and environment flags.

        Precedence order (first match wins):
          1. Explicit tuning_mode argument from the caller.
          2. TUNING_MODE environment variable.
          3. MOCK_HARDWARE=true  →  mock mode.
          4. MOCK_MOTOR=true     →  listen-only (audio without servo).
          5. Default              →  motor mode (full hardware).
        """
        # 1. Explicit argument has highest priority.
        if tuning_mode is not None:
            return self._normalize_mode(tuning_mode)
        # 2. Env var gives deployment-time override without code changes.
        env_mode = os.getenv("TUNING_MODE")
        if env_mode:
            return self._normalize_mode(env_mode)
        # 3-4. Legacy boolean env flags for backwards compatibility.
        if os.getenv("MOCK_HARDWARE", "false").lower() == "true":
            return HARDWARE_MODE_MOCK
        if os.getenv("MOCK_MOTOR", "false").lower() == "true":
            return HARDWARE_MODE_LISTEN_ONLY
        # 5. On the Pi with no overrides, run with full hardware.
        return HARDWARE_MODE_MOTOR

    def _normalize_mode(self, raw_mode: str) -> str:
        """Collapse supported external aliases into the internal mode set.

        Several user-friendly synonyms map onto the three canonical modes:
          mock        →  mock
          live, full  →  motor
          adc_only, detect_only, manual, monitor  →  listen_only
        """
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
        """Map low-level tuner output onto stable API status values.

        FreqToNote.note_tuned() can return human-readable error strings
        like "confidence too low, play string" instead of a proper
        (note, result) pair.  This method translates those into machine-
        friendly status codes the frontend can switch on.
        """
        # Normal case: the tuner returned a valid comparison result.
        if result in {"flat", "sharp", "in_tune"}:
            return note, result
        # YIN confidence was below threshold — prompt the user to play.
        if note == "confidence too low, play string":
            return None, "waiting_for_signal"
        # Detected frequency is outside the guitar range.
        if note == "input freq out of bounds":
            return None, "out_of_range"
        # Catch-all for any other unexpected tuner output.
        return None, None

    def _update_detection(
        self,
        freq: float,
        confidence: float,
        note: Optional[str],
        result: Optional[str],
    ):
        """Write the latest pitch-detection results to session state.

        Called by the worker thread (_run_live / _run_mock) after each
        pitch estimate.  Acquires _lock to ensure get_status() never
        reads a half-updated snapshot (e.g. new freq with old note).
        """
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

                # Zero the rolling audio buffer here, AFTER the prior worker
                # has been joined and its sounddevice callback can no longer
                # write into self.buffer. Doing this at the top of start()
                # races the prior session's still-live audio callback and can
                # leave a half-overwritten buffer for the new YIN call to chew
                # on, producing a spurious "confident" pitch on the very first
                # iteration.
                self.buffer = np.zeros(FRAME_SIZE)

                # Clear stale PID state so a session that follows a long pause
                # does not see a multi-second `dt` or a saturated integrator
                # on its first control_step. Guarded because in listen-only
                # mode self.motor is None.
                if self.motor is not None:
                    self.motor.reset()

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
                    target=self._run,
                    args=(string_index,),
                    daemon=True,
                    name=f"tuning-worker-s{string_index}",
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
        """Return the API-facing snapshot of the current session state.

        Acquires _lock (not _transition_lock) so it never blocks behind
        a slow start()/stop() lifecycle.  The returned dict is a shallow
        copy — callers can read it without holding any lock.
        """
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

    def _audio_callback(self, indata, _frames, _time, _status):
        """Receive a block of audio samples from the sounddevice stream.

        Called on the sounddevice C-level callback thread (not the Python
        worker thread).  We shift the rolling buffer left by n samples
        and append the new block, keeping the buffer at a fixed FRAME_SIZE
        length that the YIN estimator expects.

        Note: This write is NOT guarded by _lock for performance.  The
        worker thread reads buffer.copy(), which is atomic enough for
        numpy contiguous arrays on CPython (GIL), but under a true
        concurrent runtime a dedicated lock would be needed.
        """
        new_samples = indata[:, 0]   # Extract the mono channel.
        n = len(new_samples)
        # Slide the existing data left to make room at the end.
        self.buffer[:-n] = self.buffer[n:]
        # Append the fresh samples at the tail.
        self.buffer[-n:] = new_samples

    def _run(self, string_index: int):
        """Dispatch to the active runtime loop and collapse failures to status.

        This is the entry point for the daemon worker thread launched by
        start().  It wraps the actual loop in a try/except so that any
        unhandled exception (bad device index, I2C failure, etc.) sets
        status="error" instead of silently killing the thread.
        """
        try:
            if self.mock_hardware:
                self._run_mock(string_index)
            else:
                # Guard against sounddevice being unavailable at runtime.
                if sd is None:
                    raise RuntimeError("sounddevice is required for live input modes")
                self._run_live(string_index)
        except Exception:
            # Surface the failure through the API rather than crashing.
            with self._lock:
                self.status = "error"
        finally:
            # If the loop exited naturally (not via stop()) and we are
            # still in "tuning", transition to "done".  This catches
            # edge cases where _run_live/_run_mock return without
            # explicitly setting done (e.g. if IN_TUNE_DETECT == 0).
            if not self._stop_event.is_set() and self.status == "tuning":
                with self._lock:
                    self.status = "done"

    def _run_live(self, string_index: int):
        """Read microphone frames until the target string is stable in tune.

        Opens a sounddevice InputStream that continuously feeds audio
        blocks into _audio_callback.  Each iteration of the loop:
          1. Copies the current analysis buffer (avoids mid-write reads).
          2. Checks RMS volume to skip silence.
          3. Runs YIN pitch detection.
          4. Optionally drives the servo motor toward the target.
          5. Tracks consecutive in-tune detections with hysteresis.
        """
        in_tunes = 0  # Counter for consecutive in-tune frames.
        stream_ctx = sd.InputStream(
            device=self.device_index,
            samplerate=SAMPLE_RATE,
            channels=1,
            blocksize=HOP_SIZE,
            dtype="float32",
            callback=self._audio_callback,
        )

        with stream_ctx:
            while in_tunes < IN_TUNE_DETECT and not self._stop_event.is_set():
                # Snapshot the rolling buffer so the callback can keep
                # writing without corrupting our analysis frame.
                frame = self.buffer.copy()

                # Compute root-mean-square amplitude to gate silence.
                rms = float(np.sqrt(np.mean(frame ** 2)))
                # Ignore near-silent frames so background noise does not
                # produce spurious pitch updates or unnecessary motor
                # movement.  0.02 RMS is well below any plucked-string
                # signal but above typical ADC noise floor.
                if rms > 0.02:
                    freq, conf = yin_pitch(
                        frame, SAMPLE_RATE, LOWER_HZ_BOUND, UPPER_HZ_BOUND
                    )
                    if freq is not None and conf is not None:
                        # If a motor is attached, nudge the servo toward
                        # the target frequency using the PID controller.
                        # Confidence-gated so we don't drive the servo on
                        # noisy / low-confidence pitch estimates.
                        if self.motor is not None and conf >= 0.75:
                            desired = self.target_hz or self.tuning_freqs[string_index]
                            self.motor.control_step(desired, freq)
                        else:
                            self.motor.stop()

                        # Compare the detected pitch against the target.
                        note, result = self.tuner.note_tuned(freq, string_index, conf)
                        self._update_detection(freq, conf, note, result)

                        # Hysteresis: require IN_TUNE_DETECT consecutive
                        # "in_tune" frames to avoid premature completion
                        # from a single lucky frame.  An out-of-tune reading
                        # decrements the counter (min 0) so brief glitches
                        # reset progress.
                        if result == "in_tune":
                            in_tunes += 1
                        elif in_tunes > 0:
                            in_tunes -= 1
                else:
                    # Stop motor if no signal. Guarded because self.motor is
                    # None in listen-only mode (no servo attached).
                    if self.motor is not None:
                        self.motor.stop()

                # Sleep for roughly one hop's worth of real time so we
                # don't spin-loop faster than new audio arrives.
                ty.sleep((HOP_SIZE / SAMPLE_RATE) * SLEEP_MULTIPLIER)

        # If the loop exited because we hit IN_TUNE_DETECT (not because
        # stop() was called), transition to "done".
        with self._lock:
            if not self._stop_event.is_set():
                self.status = "done"

        # Stop motor on exit. Guarded because self.motor is None in
        # listen-only mode (no servo attached).
        if self.motor is not None:
            self.motor.stop()

    def _run_mock(self, string_index: int):
        """Simulate convergence toward target_hz for dev/testing without hardware.

        Starts at 70% of the target frequency and approaches it with an
        exponential step (25% of remaining error per iteration) plus
        Gaussian noise.  This produces a realistic convergence curve so
        the frontend can be tested without a guitar or servo.
        """
        in_tunes = 0
        # Begin 30% below target to simulate an out-of-tune string.
        simulated_freq = (self.target_hz or 100.0) * 0.7

        while in_tunes < IN_TUNE_DETECT and not self._stop_event.is_set():
            # Move 25% of the remaining error each step (exponential decay).
            simulated_freq += (self.target_hz - simulated_freq) * 0.25
            # Add small Gaussian jitter to mimic real ADC noise.
            simulated_freq += np.random.normal(0, 0.3)
            conf = 0.95  # Fixed high confidence for mock readings.
            note, result = self.tuner.note_tuned(simulated_freq, string_index, conf)
            self._update_detection(simulated_freq, conf, note, result)

            # Same hysteresis logic as _run_live.
            if result == "in_tune":
                in_tunes += 1
            elif in_tunes > 0:
                in_tunes -= 1

            # Short sleep to keep CPU usage low; real timing is irrelevant
            # in mock mode so 50ms is an arbitrary human-visible cadence.
            ty.sleep(0.05)

        with self._lock:
            if not self._stop_event.is_set():
                self.status = "done"


def create_session(
    mock_hardware: Optional[bool] = None,
    device_index: Optional[int] = None,
    tuning_mode: Optional[str] = None,
):
    """Convenience factory that translates the old mock_hardware flag.

    Retained for backwards compatibility with callers that pass
    ``mock_hardware=True`` instead of ``tuning_mode="mock"``.
    """
    requested_mode = tuning_mode
    # Map the legacy boolean flag to the canonical mode string.
    if requested_mode is None and mock_hardware is True:
        requested_mode = HARDWARE_MODE_MOCK
    return TuningSession(
        device_index=device_index,
        tuning_mode=requested_mode,
    )
