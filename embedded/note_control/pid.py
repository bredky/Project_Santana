class Pid:
    """Implements a PID controller.

    PID controller is a basic control algorithm with three gains: P (proportional), I (integral), and
    D (derivative). The control signal is calculated as $u(t) = K_p e(t) + K_i \\int e(t) dt + K_d \\frac{de(t)}{dt}$
    for error $e(t) = r(t) - y(t)$ where $r(t)$ is a desired value from the feedback sensor and
    $y(t)$ is the current value from the feedback sensor. $K_p$ is the proportional gain, $K_i$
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

        # Initialize transient state (previous error/time, integral) via reset()
        # so the same code path is shared between construction and inter-session
        # reuse.
        self.reset()

    def reset(self):
        """Clear transient PID state so the next step() starts from a clean slate.

        Call this between control sessions. Without it, a multi-second pause
        between sessions produces a huge `dt` on the first step (inflating the
        integral and derivative terms) and an integrator that has accumulated
        error from the previous session can saturate the actuator before the
        new session has even seen feedback.
        """
        # Previous error saved for calculating derivative.
        self._previous_error = 0.0

        # Previous timestep initialized to sentinel value. Will be set to timestamp on first call of step and will be used to calculate derivative.
        self._previous_time = -1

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
        if self._previous_time == -1:
            self._previous_error = error
            self._previous_time = time

        # Calculate elapsed time.
        elapsed_time = time - self._previous_time

        # Calculate and update integral.
        self._integral = self._integral + error * elapsed_time

        # Calculate derivative.
        if elapsed_time == 0:
            derivative = 0
        else:
            derivative = (error - self._previous_error) / elapsed_time

        # Update previous error and time for next step.
        self._previous_error = error
        self._previous_time = time

        # Calculate and return the control signal.
        p_term = self.kp * error
        i_term = self.ki * self._integral
        d_term = self.kd * derivative
        
        # Original output.
        # output = p_term + i_term + d_term

        # Broken output.
        output = p_term + i_term
        return output
