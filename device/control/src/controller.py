from pid import Pid

# Controller class. Implements cascaded pid control logic for a single motor, encoder, and pitch input.
class Controller:
    def __init__(self, pitch_kp : float, pitch_ki : float, pitch_kd : float, velocity_kp : float, velocity_ki : float, velocity_kd : float):
        # Create pitch and velocity PIDs.
        self.pitchPid = Pid(pitch_kp, pitch_ki, pitch_kd)
        self.velocityPid = Pid(velocity_kp, velocity_ki, velocity_kd)

    # Perform a control step. Inputs desired and measured pitch in Hz, measured motor velocity in rad/s, time in seconds.
    # Outputs a control signal to motor in amps.
    def step(self, desired_pitch_hz, measured_pitch_hz, measured_motor_velocity_rad_s, time_s):
        # Calculate pitch error.
        error_pitch_hz = desired_pitch_hz - measured_pitch_hz

        # Get desired velocity from pitch pid.
        desired_motor_velocity_rad_s = self.pitchPid.step(error_pitch_hz, time_s)

        # Calculate velocity error.
        error_motor_velocity_rad_s = desired_motor_velocity_rad_s - measured_motor_velocity_rad_s

        # Return control signal in amps.
        return self.velocityPid.step(error_motor_velocity_rad_s, time_s)

