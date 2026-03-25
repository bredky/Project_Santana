from embedded.note_control.pid import Pid
from embedded.note_control.pwm_motor import PWMMotor

def pid_p_test():
    """ Test p gain of PID controller. Throws assertation error on fail.
    """

    # Initialize pid with gains 1, 0, 0.
    pid1 = Pid(1, 0, 0)

    # Test response to different errors.
    assert pid1.step(5, 0) == -5
    assert pid1.step(0, 1) == 0
    assert pid1.step(-5, 2) == 5

    # Initialize pid with gains 5, 0, 0
    pid2 = Pid(5, 0, 0)

    # Test response to different errors.
    assert pid2.step(5, 0) == -25
    assert pid2.step(0, 1) == 0
    assert pid2.step(-5, 2) == 25

    # Test successful.

def pid_i_test():
    """Test i gain of PID controller. Throws assertation error on fail.
    """

    # Initialize pid with gains 0, 5, 0.
    pid1 = Pid(0, 1, 0)

    # Test response to different errors.
    assert pid1.step(5, 0) == 0
    assert pid1.step(5, 1) == -5
    assert pid1.step(5, 2) == -10
    assert pid1.step(0, 3) == -10
    assert pid1.step(-5, 4) == -5
    assert pid1.step(-5, 5) == 0
    assert pid1.step(-5, 6) == 5
    assert pid1.step(-5, 7) == 10
    assert pid1.step(0, 8) == 10

    # Initialize pid with gains 0, 5, 0
    pid2 = Pid(0, 5, 0)

    # Test response to different errors.
    assert pid2.step(5, 0) == 0
    assert pid2.step(5, 1) == -25
    assert pid2.step(5, 2) == -50
    assert pid2.step(0, 3) == -50
    assert pid2.step(-5, 4) == -25
    assert pid2.step(-5, 5) == 0
    assert pid2.step(-5, 6) == 25
    assert pid2.step(-5, 7) == 50
    assert pid2.step(0, 8) == 50

    # Test successful.

def pid_d_test():
    """Test d gain of PID controller. Throws assertation error on fail.
    """

    # Initialize pid with gains 0, 0, 1.
    pid1 = Pid(0, 0, 1)

    # Test response to different errors.
    assert pid1.step(0, 0) == 0
    assert pid1.step(0, 1) == 0
    assert pid1.step(5, 2) == -5
    assert pid1.step(5, 3) == 0
    assert pid1.step(0, 4) == 5
    assert pid1.step(0, 5) == 0
    assert pid1.step(-5, 6) == 5
    assert pid1.step(-5, 7) == 0
    assert pid1.step(0, 8) == -5
    assert pid1.step(0, 0) == 0

    # Initialize pid with gains 0, 0, 5
    pid2 = Pid(0, 0, 5)

    # Test response to different errors.
    assert pid2.step(0, 0) == 0
    assert pid2.step(0, 1) == 0
    assert pid2.step(5, 2) == -25
    assert pid2.step(5, 3) == 0
    assert pid2.step(0, 4) == 25
    assert pid2.step(0, 5) == 0
    assert pid2.step(-5, 6) == 25
    assert pid2.step(-5, 7) == 0
    assert pid2.step(0, 8) == -25
    assert pid2.step(0, 0) == 0

    # Test successful.

def pwm_motor_init_test():
    """Test initialization of pwm motor class. Does not control hardware. Throws assertation error on fail.
    """

    # Initialize the PWMMotor with arbitrary PID gains.
    kp = 10
    ki = 2
    kd = 5

    pwm_motor = PWMMotor(None, kp, ki, kd)

    # Check that gains were set correctly.
    assert pwm_motor.servo_pid.kp == kp
    assert pwm_motor.servo_pid.ki == ki
    assert pwm_motor.servo_pid.kd == kd

def main():
    """ Entry point for running tests. Throws assertation error if test fails. 
    Prints success message if all tests pass successfully.
    """

    # Run tests.
    pid_p_test()
    pid_i_test()
    pid_d_test()
    pwm_motor_init_test()

    print("All tests passed successfully.")
    
if __name__ == "__main__":
    main()