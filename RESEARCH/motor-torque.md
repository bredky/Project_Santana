# Research Report

## Motor Torque

### Summary of Work

Evaluated four continuous rotation servos to determine a cost effective option that meets our required continous torque of 2.88 kg-cm. After review, we concluded that the TD-8825MG Digital Servo [^4] is the ideal choice given our criteria.

### Motivation

Need to determine a motor to purchase that can apply adequate torque to move the tuning pegs, is cost effective, can continuously rotate, and can be controlled via PWM.

### Time Spent

75 minutes

### Results

Determined that we would require 2.88 kg-cm continuous torque to move guitar tuning pegs.

2000 Series Dual Mode Servo (25-2, Torque) [^1]

At 7.4V, has a stall torque of 25.2 kg-cm with a continuous torque of approximately 5.04 kg-cm (20% stall torque). This motor surpasses our required torque rating by double the amount, but the motor plus the required 3102 Series Dual Mode Servo Programmer would cost $49.98.

HSR-1425CR Servo [^2]

At 6V, has a stall torque of 3.1 kg-cm with a continuous torque of approximately 0.62 kg-cm (20% stall torque). This motor does not meet our required torque rating and would require an external gearbox with at least a 4:1 reduction  to be considerable. The motor is cost effective however at $20.99. 


Continuous Rotation Servo - FeeTech FS5103R [^3]

At 6V, has a stall torque of 3.2 kg-cm with a continuous torque of approximately 0.64 kg-cm (20% stall torque). This motor does not meet our required torque rating and would require an external gearbox with at least a 4:1 reduction  to be considerable. The motor is very cost effective however at $11.95. 

TD-8825MG Digital Servo [^4]

At 8.4V, has a stall torque of 26.8 kg-cm with a continuous torque of approximately 5.36 kg-cm (20% stall torque). This motor meets our required torque rating and is relatively inexpensive at $19.99 via the supplyer DIYmall on Amazon (note that this part may be found elsewhere under different brand names). Due to the high voltage requirements, we will need a seperate power supply to power this motor.

Conclusion

TD-8825MG Digital Servo is the ideal choice given its 5.36 kg-cm continuous torque (double the required continous torque of 2.88 kg-cm), its low cost at $19.99, its continuous rotation capability, and ability to be commanded via PWM.

### Sources

- 2000 Series Dual Mode Servo (25-2, Torque) [^1]

[^1]: https://www.servocity.com/2000-series-dual-mode-servo-25-2/

- HSR-1425CR Servo [^2]

[^2]: https://www.servocity.com/hsr-1425cr-servo/

- Continuous Rotation Servo - FeeTech FS5103R [^3]

[^3]: https://www.adafruit.com/product/154

- TD-8825MG Digital Servo [^4]

[^3]: https://a.co/d/0999LED7