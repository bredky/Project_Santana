#Research Report

##Determining Types of Sensors with pros and cons

###Contact Microphone
I first explored the use of contact mics like the piezo sensors. A current and successful automatic guitar tuner, the Roadie 4, uses this approach. 

**Pros**
- Contact tuners can avoid noise by using a direct contact to the guitar.
- Allows users to avoid needing an extra chord and extra step in setup.
- Widely used for clip on and automatic guiat tuners so online support can be found.
- Involves a very minimal setup with raspberry Pi 5 and python, two resources our group is comfortable with

**Cons**
- Requires a very stable physical connection to the guitar
- Would increase the time require to implement signal reading
- Motor movements are likely to create noise in the detection of hz. 
- Reuires an audio interface

###Using a stereo, USB, Aux signal into the Pi
The Pi 5 that the group has decided to use does not have an ADC, this poses the issue of running using the Pi 5 to detect pitch. One soultion many have used is an additional ADC chip that is added to the Pi 5 to convert the signal

**Pros**
- In theory should be easier to impliment
- Has a more stable connection
- Inexpensive

**Cons**
- Still does not solve the issue of no ADC on board of the Pi 5
- Requires a physical chord connected to the guitar

##Important Discoveries
In any found solutions, we must tackle the fact that there is no ADC on the Pi 5. Additionally, a work around using a Pico is problamatic as the guitar outputs an AC current that has to be modified for the Pico to safely use. 

##Summation
Given the fact that we still require an ADC and that added complexity, a simple AUX or USB connection should provide an obtainable, inexpensive, and effiecient way to capture the signal. As the Pi 5 lack an Aux input, a direct line into a ADC to an amplifier with a USB into the 5 seems to be the best options

**Sources**
https://www.swamp.net.au/articles/piezo-tuners.html?srsltid=AfmBOoqSn1oMKNTt3vS6bur3eEO-LA_LcEYSB9slsSyqlwTIC4qzfDIN
https://www.instructables.com/How-to-Use-a-Piezo-Buzzer-With-a-Raspberry-Pi/
https://forums.raspberrypi.com/viewtopic.php?t=20559
