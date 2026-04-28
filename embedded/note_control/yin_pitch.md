# YIN Pitch Detection

## Purpose
The module implements a YIN fundemental frequency estimnation algorithm across small frame of audio and returns an estimated pitch in Hz and a confidence value

## What is does not do
- Estimate note
- Capture audio
- Smooth across frames

## Pipeline
1. Removes DC offset
2. Bandpass filter
3. Trimming
4. Windowing
5. YIN algorithm estimation
6. Converts lag to Hz
7. Estimates Confidence Percentage

## YIN Core
- Difference function computes squared error between the signal and time-shifted versions to measure periodic similarity.
- CMND normalizes to remove the bias
- Threshold locates the first dip
- Parabolic interpolation refines the tau value

## Parameters
Frame
- a 1d numpy array of audio samples. Each value is the voltage at a given time (Time Domain)
- Short duration of time, about 20-40 ms
- Sampled using the sample_rate_hz
- Assumed to have a relatively similar pitch
sample_rate_hz
- highly important and will need to be adjusted
- amplitutdes measured ever second
- relies on our ADC or audio interface
- must match tghe the true sampling rate of the audio frame!!
min_freq_hz
- A clamp on the smallest value of hz allowed to read
- E1 is likely the absolute lowest a guitar could use, ab 41 hz
max_freq_hz
- A clamp of the largest value of hz allowed to read
- A4 is likely as high as we'd need to go, ab 455 hz
threshold
- How deep the CMND dip must be to be valid
- Essentially sensitivity and false positives
- Not about if a pitch is detected
- I found 70 to be very good
rms_threshold
- Used for noise gating
- if rms energy of the frame is below this, the function returns None, 0.0
- 400 seemed to work

## Failure
Return (None, 0.0) when:
- Energy is too low
- There is not a dip in the CMND below the threshold
- Tau does not have valid bounds

## Usage
Please look at `prototypes/note_control/live_test.py` where I used my amp as an audio interface. Run it from `<repo-root>` with `PYTHONPATH=.` so `embedded.note_control` imports resolve (see `embedded/note_control/README.md`). Note the following
- My amp has a predetermined sampling rate of 44100 hz thus I used that
- used sound device and numpy to get frames
- Device index can be found in terminal with python3 -c "import sounddevice as sd; print(sd.query_devices())"


