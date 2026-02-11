# Research Report

## Processors

### Summary of Work

I researched three common, entry-level microprocessors and microcontrollers that we could potentially use to run our device software. These three proecssors are the Raspberry Pi 5, Raspberry Pi Pico 2, and the Arduino Uno Rev3. 

### Motivation

Ideally we want our tuning system to be self-contained and not have to run using an external computer. The goal of this research report is to investigate different computers/processors to run our on-device software on and determine their strengths and weaknesses.

### Time Spent

1 hour and 30 minutes

### Results

Raspberry Pi 5 [^1]

The Raspberry Pi 5 is not a microcontroller, meaning it can run code in a standard operating system like Linux. The 1GB RAM model costs $45.00, and higher RAM models can be purchased for a greater cost. As of now I am unsure how much memory we would need for our project. Processor runs at 2.4Ghz clock speed, has 4 cores, and uses ARM64 architecture, which should be adequate for our project. Pi 5 has WiFi, Bluetooth, an Ethernet port, 4 USB ports, and a 40-pin header that can be used for I2C, SPI, UART, etc communication, which should satisfy our need to our database and any motor drivers or sensor input. Pi 5 footprint is 3.35 x 2.2 inches, so this should be accounted for when designing the device. 

Raspberry Pi Pico 2 [^2]

The Raspberry Pi Pico 2 is a microcontroller, meaning it runs software without an operating system. Pico 2 is very inexpensive at $5.00. Processor is very limited, with 150Mhz clock speed and one core, so it may not support our project needs. Likewise, Pico 2 only has 520 KB of memory which may be prohibitive for us. We can not run a JVM on Raspberry Pi Pico 2, so Java can not be used for development. Common programming languages for Raspberry Pi Pico 2 are C, C++, and MicroPython. Because it is a microcontroller, it may be more reliable to run our software on as it is a simpler environment. Pico 2 has 2 UART, 2 SPI controllers, 2 I2C controlelrs, 24 PWM channels, 3 ADC channels, 1 USB port, 12 PIO state machines. Pico 2 W also supports WiFi and Bluetooth. The Pico 2 W should be sufficient for communication with database and hardware. Pico 2 footprint is 2.01 x 0.83 inches, which should be acceptable for our device.

Arduino Uno Rev3 [^3]

The Arduino Uno Rev3 is a microcontroller, meaning it runs software without an operating system. Uno is moderately priced at $27.60. Processor is extremely limited, with 16Mhz and one core, so it may not support our project needs. Uno also have only 32 KB of memory, which may be prohitive. We can not run a JVM on Uno, so Java can not be used for development. Common programming languages for Uno include C, C++, and the Arduino Programming Lanugage. Because it is a microcontroller, it may be more reliable to run our software on as it is a simpler environment. Includes a USB port and UART, SPI, I2c/TWI and general digital and analog pins. Arduino Uno WiFi Rev2 also has WiFi support, which we need to connect to our database, but the cost of this model is significantly more at $45.00.

Conclusion

Overall, I believe that we should primarily consider the Raspberry Pi 5 with 1-2 GB RAM and the Raspberry Pi Pico 2 W. Which one we pick depends on the constraints of our project. If we want to be able to run a local database on our device, use Java, use a wired Ethernet connection, or display to a monitor, then we should use a Raspberry Pi 5. If none of these are requirements, then a Raspberry Pi Pico 2 W should be used as it is much less expensive, has a smaller footprint, and fulfills all other requirements. Arduino Uno Rev3 will not be considered as the Raspberry Pi Pico 2 W is superior in nearly all of the relevant categories discussed.

### Sources

- Raspberry Pi 5 [^1]

[^1]: https://www.raspberrypi.com/products/raspberry-pi-5/

- Raspberry Pi Pico 2 [^2]

[^2]: https://www.raspberrypi.com/products/raspberry-pi-pico-2/

- Arduino Uno Rev3 [^3]

[^3]: https://store-usa.arduino.cc/collections/boards-modules/products/arduino-uno-rev3