# Entry point for running tests.

from embedded.note_control.pid import Pid
from embedded.note_control.pwm_motor import PWMMotor

# Test p gain of PID controller.
def pid_p_test():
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

# Test i gain of PID controller.
def pid_i_test():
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

# Test d gain of PID controller.
def pid_d_test():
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

# Test initialization of pwm motor class. Does not control hardware.
def pwm_motor_init_test():
    # Initialize the PWMMotor with arbitrary PID gains.
    kp = 10
    ki = 2
    kd = 5

    pwm_motor = PWMMotor(None, kp, ki, kd)

    # Check that gains were set correctly.
    assert pwm_motor.servoPID.kp == kp
    assert pwm_motor.servoPID.ki == ki
    assert pwm_motor.servoPID.kd == kd

def main():
    # Run tests.
    pid_p_test()
    pid_i_test()
    pid_d_test()
    pwm_motor_init_test()

    print("All tests passed successfully.")
    
if __name__ == "__main__":
    main()