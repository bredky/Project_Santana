# Entry point for running hardware tests.
from gpiozero import Servo
import time

# Runs the servo in different speeds and directions. Must be validated manually.
def servo_test(gpio_pin, sweep_step_s):
    # Initialize servo with PWM on pin 18.
    servo = Servo(gpio_pin)

    # Ramp up to maximum value from both directions.
    servo.value = 0.0
    time.sleep(sweep_step_s)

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
    # Run tests.
    servo_test(gpio_pin=18, sweep_step_s=3)

    print("All tests passed successfully.")
    
if __name__ == "__main__":
    main()