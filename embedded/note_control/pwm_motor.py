"""PWM-driven continuous-rotation servo wrapper for the tuning peg.

The :class:`PWMMotor` class glues together the :class:`Pid` controller
defined in :mod:`embedded.note_control.pid` and the gpiozero ``Servo``
driver so the live tuning loop can issue a single :meth:`control_step`
call per frame and let the controller decide how hard to drive the peg.

Imports are guarded so this module can also be imported on dev machines
that do not have ``gpiozero`` installed; in that case ``Servo`` is set
to ``None`` and the wrapper degrades to a no-op so unit tests can still
construct a :class:`PWMMotor` instance.
"""

import time

try:
    from gpiozero import Servo
except ImportError:
    Servo = None

try:
    from .pid import Pid
except ImportError:
    from pid import Pid


class PWMMotor:
    """Represents a continuous rotation servo motor controlled via a pulse width modulation signal
    with a PID controller. PWM signal must come from a specified Raspberry Pi pin.
    """
    def __init__(self, gpio_pin : int, kp : float, ki : float, kd : float, control_offset=0.1, stop_deadband=0.015):
        """Constructor for PWMMotor.

        Args:
            gpio_pin: PIN to out PWM signal on. These refer to Raspberry PI pins.
            kp: The proportional gain of the PID controller.
            ki: The integral gain of the PID controller.
            kd: The derivative gain of the PID controller.
        """
        # Create a PID controller to control the motor.
        self.servo_pid = Pid(kp, ki, kd)
        self.gpio_pin = gpio_pin
        self.control_offset = control_offset
        self.stop_deadband = stop_deadband

        # Create gpiozero servo object to control motor. Do not initialize if no pin set.
        if self.gpio_pin is not None and Servo is not None:
            self.servo = Servo(pin=gpio_pin, min_pulse_width=0.0005, max_pulse_width=0.0025, frame_width=0.02)
            self.servo.value = None
        else:
            self.servo = None

    def control_step(self, desired_pitch_hz : float, measured_pitch_hz : float):
        """Perform control step that determines control signal from PID and outputs control
        signal as a PWM signal to the motor.

        Args:
            desired_pitch_hz: The desired guitar pitch in Hz to tune the peg to.
            measured_pitch_hz: The current guitar pitch in Hz measured from ADC. This is the feedback.
        """
        pitch_error_hz = desired_pitch_hz - measured_pitch_hz
        # Gettimg the raw signal to determine if movement is outside deadband
        raw_command = -self.servo_pid.step(pitch_error_hz, time.time())
        print(raw_command)
        # Check deadband
        if abs(raw_command) < self.stop_deadband:
            self.stop()
            return

        # Apply offset before clipping so the saturation bounds are tight on
        # the actual command sent to the servo (not on the PID output alone).
        pre_clip = raw_command + self.control_offset

        # Clip to [-0.9, 0.9] (slightly inside [-1, 1] to leave headroom for
        # the gpiozero Servo bounds check).
        if pre_clip > 0.9:
            control_signal = 0.9
        elif pre_clip < -0.9:
            control_signal = -0.9
        else:
            control_signal = pre_clip

        # Control the motor with control signal.
        if self.servo is not None:
            self.servo.value = control_signal

    def stop(self):
        """Release the servo so it stops drawing current.

        Setting ``servo.value = None`` cuts the PWM signal, which on a
        continuous-rotation servo is the canonical "no movement" command.
        Safe to call when no servo is attached (listen-only or mock mode).
        """
        if self.servo is not None:
            self.servo.value = None

    def reset(self):
        """Reset the underlying PID controller's transient state.

        Called between tuning sessions so the new session does not inherit a
        stale integrator or a multi-second `dt` from the previous session's
        last step() call.
        """
        self.servo_pid.reset()
