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
    def __init__(self, gpio_pin : int, kp : float, ki : float, kd : float):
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

        # Create gpiozero servo object to control motor. Do not initialize if no pin set.
        if self.gpio_pin is not None and Servo is not None:
            self.servo = Servo(gpio_pin)
        else:
            self.servo = None

    
    def control_step(self, desired_pitch_hz : float, measured_pitch_hz : float):
        """Perform control step that determines control signal from PID and outputs control
        signal as a PWM signal to the motor.

        Args:
            desired_pitch_hz: The desired guitar pitch in Hz to tune the peg to.
            measured_pitch_hz: The current guitar pitch in Hz measured from ADC. This is the feedback.
        """
        # Calculate pitch error.
        pitch_error_hz = desired_pitch_hz - measured_pitch_hz

        # Generate a control signal to the motor.
        control_signal = self.servo_pid.step(pitch_error_hz, time.time())

        # Clip the control signal between -1 and 1.
        if control_signal > 1.0:
            control_signal = 1.0
        elif control_signal < -1.0:
            control_signal = -1.0
        
        # Control the motor with control signal.
        if self.servo is not None:
            self.servo.value = control_signal
