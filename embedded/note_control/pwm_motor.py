import time

try:
    from gpiozero import Servo
except ImportError:
    Servo = None

try:
    from .pid import Pid
except ImportError:
    from pid import Pid

# Controls a PWN servo motor with a PID.
class PWMMotor:
    def __init__(self, GPIOPin : int, kp : float, ki : float, kd : float):
        # Create a PID controller to control the motor.
        self.servoPID = Pid(kp, ki, kd)
        self.GPIOPin = GPIOPin

        # Create gpiozero servo object to control motor. Do not initialize if no pin set.
        if self.GPIOPin is not None and Servo is not None:
            self.servo = Servo(GPIOPin)
        else:
            self.servo = None

    
    def control_step(self, desired_pitch_hz : float, measured_pitch_hz : float):
        # Calculate pitch error.
        pitch_error_hz = desired_pitch_hz - measured_pitch_hz

        # Generate a control signal to the motor.
        control_signal = self.servoPID.step(pitch_error_hz, time.time())

        # Clip the control signal between -1 and 1.
        if control_signal > 1.0:
            control_signal = 1.0
        elif control_signal < -1.0:
            control_signal = -1.0
        
        # Control the motor with control signal.
        if self.servo is not None:
            self.servo.value = control_signal
