# Research Report

## Audio signal handling within the raspberry pi

### Summary of Work

I researched ways to detect a note given an input signal. I looking through algorithms of converting the signals to
a frequency and then ways to write the algorithms into code. 

### Motivation

The signal handling is an essential part of the functionality of the tuner design. The pi needs to know what frequency
a string is playing to know whether the string is in tune or not.

### Time Spent

60 minutes were spent reading documentation and reports from other, similar, projects. 

### Results

Using python FFT and audio libraries, input signals can be read and processed into note values. For testing purposes,
it would be a good idea to use pre recorded samples with known frequencies to verify the note value. The flow of the note
detection will go as follows:
- acquire audio
- convert signal into a frequency value
- map the frequency to its corresponding note
- display the result (final product: display on web portal, testing: output to terminal)

### Sources

- Nerd With a Thingamajig Blog: Guitar Tuner
- Master-Studios: How to Program a Music Note Detector in Python3 in 27 Minutes

[^1]: (https://nerdwithathingamajig.wordpress.com/guitar-tuner/)
[^2]: https://master-studios.com/how-to-program-a-music-note-detector-in-python3-in-27-minutes/

