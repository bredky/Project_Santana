# Research Report

## Servo vs. Stepper Motors for Automated Tuning

### Summary of Work

I researched the differences between stepper and servo motors to determine the optimal actuator for our automated guitar tuning system. I investigated their control mechanisms (open vs. closed loop), torque-speed curves, and power consumption profiles to validate/confirm our choice of a servo motor.

### Motivation

Our automated tuner relies on winding guitar strings, which presents a dynamically increasing load as the string tension rises. We need a motor that won't lose its position under tension, operates efficiently on battery power, and integrates smoothly with our PID control logic. I needed to confirm my intial guess that a servo motor's characteristics outperform a stepper motor for this specific application.

### Time Spent

~2 hours researching motor architectures, reviewing torque curves, and making technical comparisons between servos and stepper motors.

### Results

Based on the research, servo motors are definitively the better choice for our automated guitar tuner compared to stepper motors. Here are the key findings:

* **Closed-Loop Control vs. Open-Loop:** Stepper motors typically operate in an open-loop system, moving in fixed increments without feedback. If the required torque exceeds the motor's capability, such as when string tension sharply increases, stepper motors can stall or "lose steps," causing the system to lose its positional accuracy. Servo motors operate on a closed-loop system using an encoder, continuously monitoring and correcting their position in real-time.
* **Torque Performance:** The torque of a stepper motor drops off significantly as its rotational speed increases. In contrast, servo motors maintain a consistent and high torque output across a wide speed range. They can also temporarily deliver peak torque to overcome sudden load variations.
* **Power Consumption and Battery Life:** Because stepper motors require constant current to hold their position—even when stationary—they are highly inefficient and consume continuous power. Servo motors are much more energy-efficient. They only draw current proportional to the load required to maintain their position.

### Sources

- igus: Servo Motor vs. Stepper Motor[^1]
- Wevolver: Stepper vs Servo Motors[^2]
- Actuonix: Stepper Motors vs. Servo Motors[^3]
- Valin: Which Motors Are the Best: Servos or Steppers?[^4]
- Design News: Stepper vs Servo Motors[^5]

[^1]: https://toolbox.igus.com/motion-plastics-blog/servo-motor-vs-stepper-motor/
[^2]: https://www.wevolver.com/article/stepper-vs-servo-motors-a-comprehensive-comparison-for-your-next-project
[^3]: https://www.actuonix.com/stepper-motors-vs-servo-motors
[^4]: https://www.valin.com/resources/articles/which-motors-are-the-best-servos-or-steppers
[^5]: https://www.designnews.com/motors-actuators-conveyors/stepper-vs-servo-motors-pros-cons-how-to-choose-the-right-one