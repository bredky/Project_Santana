# Research Report

## Continuous Servos and Python Control Libraries

### Summary of Work

I researched specific types of servo motors to determine the most suitable variant for our automated guitar tuner project. Additionally, I evaluated several Python libraries (`Adafruit_CircuitPython_Motor`, `gpiozero`, and `pigpio`) to identify the best software interface for controlling the motor via our Raspberry Pi 5.

### Motivation

While we previously decided on using a servo motor instead of a stepper motor, we needed to specify the exact type of servo (standard positional vs. continuous rotation) to ensure it meets our string winding requirements. Furthermore, we needed to select a compatible and efficient Python library to handle the motor's PID control logic on our specific hardware (Raspberry Pi 5) without running into compatibility or feature limitations. 

### Time Spent

~2 hours reviewing servo datasheets, evaluating Python hardware control libraries, and checking hardware compatibility for the Raspberry Pi 5.

### Results

The optimal setup requires a **Continuous Rotation Servo** and the **Adafruit CircuitPython Motor** library. 

**Servo Selection: Continuous Rotation**
* Standard positional servos are typically limited to a 180-degree or 360-degree range, which is insufficient for winding a guitar string multiple times[^1].
* Continuous rotation servos allow for a higher range of motion(ex. around 3.5 rotations), operating similarly to a DC motor but with the geared torque of a servo[^2]. 
* Instead of specifying a target angle, the control signal determines the speed and direction of rotation, which aligns perfectly with our continuous PID control loop for tuning[^2]. 

**Python Library Selection: Adafruit CircuitPython Motor**
* The Adafruit `CircuitPython_Motor` library features a pre-built `ContinuousServo` class specifically designed for this hardware, which will significantly simplify our motor control logic[^3][^4].
* `gpiozero` was evaluated but currently lacks a dedicated class or built-in support for continuous servo control, making it less ideal for our specific use case[^5].
* `pigpio` was considered for lower-level PWM control but is unfortunately not compatible with the new architecture of our Raspberry Pi 5 hardware.

### Sources

- Amazon: Digital Torque Waterproof Servo[^1]
- Adafruit: Continuous Rotation Servo Technical Details[^2]
- GitHub: Adafruit_CircuitPython_Motor Repository[^3]
- Adafruit Learning System: High-Level Servo Control[^4]
- Gpiozero Documentation: Recipes for Servos[^5]

[^1]: https://www.amazon.com/Digital-Torque-Waterproof-Suitable-Control/dp/B08YDQ2K2T
[^2]: https://www.adafruit.com/product/154#technical-details
[^3]: https://github.com/adafruit/Adafruit_CircuitPython_Motor
[^4]: https://learn.adafruit.com/using-servos-with-circuitpython/high-level-servo-control
[^5]: https://gpiozero.readthedocs.io/en/stable/recipes.html#servo