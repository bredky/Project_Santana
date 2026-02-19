# Entry point for running tests.

from pid import Pid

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

def main():
    # Run tests.
    pid_p_test()

    print("All tests passed successfully.")
    
if __name__ == "__main__":
    main()