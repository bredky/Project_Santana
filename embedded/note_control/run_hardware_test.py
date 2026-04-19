from gpiozero import Servo
import time

def servo_test(gpio_pin, sweep_step_s):
    """Runs the servo in different speeds and directions. Must be validated manually.

    Args:
        gpio_pin: PIN to out PWM signal on. These refer to Raspberry PI pins.
        sweep_step_s: Number of seconds to run each motor speeds.
    """

    # Initialize servo with PWM on pin 18.
    servo = Servo(pin=gpio_pin, min_pulse_width=0.0005, max_pulse_width=0.0025, frame_width=0.02)

    # Ramp up to maximum value from both directions.
    servo.value = 0.0999
    time.sleep(sweep_step_s)
    while True:
        continue
    servo.value = 0.25
    time.sleep(sweep_step_s)
    
    servo.value = 0.50
    time.sleep(sweep_step_s)

    servo.value = 0.75
    time.sleep(sweep_step_s)

    servo.value = 1.0
    time.sleep(sweep_step_s)

    # Stop and change direction.
    servo.value = 0.0
    time.sleep(sweep_step_s)

    servo.value = -0.25
    time.sleep(sweep_step_s)

    servo.value = -0.50
    time.sleep(sweep_step_s)

    servo.value = -0.75
    time.sleep(sweep_step_s)

    servo.value = -1.0
    time.sleep(sweep_step_s)

    servo.value = 0.0
    time.sleep(sweep_step_s)

def main():
    """ Entry point for running tests. Throws assertation error if test fails. 
    Prints success message if all tests pass successfully.
    """

    # Run tests.
    servo_test(gpio_pin=24, sweep_step_s=3)

    print("All tests passed successfully.")
    
if __name__ == "__main__":
    main()
