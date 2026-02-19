from pid import Pid

# Controller class. Implements cascaded pid control logic for a single motor, encoder, and pitch input.
class Controller:
    def __init__(self, pitchKp : float, pitchKi : float, pitchKd : float, velocityKp : float, velocityKi : float, velocityKd : float):
        # Create pitch and velocity PIDs.
        self._pitchPid = Pid(pitchKp, pitchKi, pitchKd)
        self._velocityPid = Pid(velocityKp, velocityKi, velocityKd)

    # Perform a control step. Inputs desired and measured pitch in Hz, measured motor velocity in rad/s, time in seconds.
    # Outputs a control signal to motor in amps.
    def step(self, desiredPitchHz, measuredPitchHz, measuredMotorVelocityRadS, timeS):
        # Calculate pitch error.
        errorPitchHz = desiredPitchHz - measuredPitchHz

        # Get desired velocity from pitch pid.
        desiredMotorVelocityRadS = self._pitchPid.step(errorPitchHz, timeS)

        # Calculate velocity error.
        errorMotorVelocityRadS = desiredMotorVelocityRadS - measuredMotorVelocityRadS

        # Return control signal in amps.
        return self._velocityPid.step(errorMotorVelocityRadS, timeS)

