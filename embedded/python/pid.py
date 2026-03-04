# Class implements a PID controller.
class Pid:
    def __init__(self, kp : float, ki : float, kd : float):
        # Save the PID gains kp, ki, and kd.
        self.kp = kp
        self.ki = ki
        self.kd = kd

        # Save previous error for calculating derivative.
        self._previousError = 0.0

        # Initialize previous timestep to sentinel value. Will be set to timestamp on first call of step. 
        self._previousTime = -1

        # Initialize integral variable for calculating integral over each timestep.
        self._integral = 0.0

    # Perform a PID step. Returns the control signal.
    def step(self, error, time):
        # Initialize previous error and previous time.
        if self._previousTime == -1:
            self._previousError = error
            self._previousTime = time

        # Calculate elapsed time.
        elapsedTime = time - self._previousTime

        # Calculate and update integral.
        self._integral = self._integral + error * elapsedTime 

        # Calculate derivative.
        if elapsedTime == 0:
            derivative = 0
        else:
            derivative = (error - self._previousError) / elapsedTime

        # Update previous error and time for next step.
        self._previousError = error
        self._previousTime = time

        # Calculate and return the control signal.
        return -self.kp * error + -self.ki * self._integral + -self.kd * derivative
