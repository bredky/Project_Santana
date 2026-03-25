class Pid:
    """Implements a PID controller.

    PID controller is a basic control algorithm with three gains: P (proportional), I (integral), and
    D (derivative). The control signal is calculated as $u(t) = K_p e(t) + K_i \int e(t) dt + K_d \frac{de(t)}{dt}$
    for error $e(t) = r(t) - y(t)$ where $r(t)$ is a desired value from the feedback sensor and
    $y(t)$ is the current value from the feedback sensor. $K_p$] is the proportional gain, $K_i$
    is the integral gain, and $K_d$ is the derivative gain.

    Note that the $ symbol wrapped around text represents LaTeX typesetting.
    """
    def __init__(self, kp : float, ki : float, kd : float):
        """ The constructor for Pid.

        Args:
            kp: The proportional gain of the PID controller.
            ki: The integral gain of the PID controller.
            kd: The derivative gain of the PID controller.
        """

        # Proportional gain.
        self.kp = kp

        # Integral gain.
        self.ki = ki

        # Derivative gain.
        self.kd = kd

        # Previous error saved for calculating derivative.
        self._previousError = 0.0

        # Previous timestep initialized to sentinel value. Will be set to timestamp on first call of step and will be used to calculate derivative.
        self._previousTime = -1

        # Initialize integral variable for calculating integral over each timestep.
        self._integral = 0.0

    def step(self, error : float, time : float):
        """ Perform a PID step. Returns the control signal.
        
        Args:
            error: Error between setpoint and current feedback signal. Error = setpoint - current.
            time: Current time in arbitrary units (e.g. seconds).

        Returns:
            float: PID control signal.
        """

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
        return self.kp * error + self.ki * self._integral + self.kd * derivative
