# Takes in an input frequency reading and confidence value from signal handling
# module and based on frequency value assigns the corresponding open string, if
# the confidence value > 80%, else no note is read

import math
from typing import Optional, Tuple

# An array of strings is set, such that the highest string (E4) is set is the
# 0th item in the array because musicians call the highest string the 1st
# string, and for consistency's sake, that is the convention. 

# tuningSetNotes = ["E4", "B3", "G3", "D3", "A2", "E2"]
# tuningSetFreqReference = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]

# NOTE: The above commented code is a hard coded tuning set. Uncomment to test
# or to guarantee standard tuning. With FastAPI, tuning sets will be imported
# into this script. String index to tune will be imported with tuning set so
# that the tuner doesn't have to 'guess' which string is being tuned. 

tuningSetFreqReference = -1             # input from FastAPI
stringIndex = -1                        # input from FastAPI

# since hz is logarithmic, the unit of cents will be used to compare frequencies
# +-5 cents within reference is considered 'in tune'
TOLERANCE_CENTS = 5
centsMultiplier = 2 ** (TOLERANCE_CENTS / 1200)

tuningSetFreqUpperLim = [
    f * centsMultiplier for f in tuningSetFreqReference
]

tuningSetFreqLowerLim = [
    f / centsMultiplier for f in tuningSetFreqReference
]

# take the average value of adjacent reference frequencies to find frequency's
# closest note
tuningSetStringCutoffs = [
    (tuningSetFreqReference[0] + tuningSetFreqReference[1]) / 2, # ~288 hz in standard
    (tuningSetFreqReference[1] + tuningSetFreqReference[2]) / 2, # ~221 hz in standard
    (tuningSetFreqReference[2] + tuningSetFreqReference[3]) / 2, # ~171 hz in standard
    (tuningSetFreqReference[3] + tuningSetFreqReference[4]) / 2, # ~128 hz in standard
    (tuningSetFreqReference[4] + tuningSetFreqReference[5]) / 2] # ~96 hz in standard


# TODO: dont need this method??
# method called to convert frequency reading 
def assignFreqToNote(freq: float, confidence: float):
    # check for actual signals in range of guitar strings
    if (freq > 400) or (freq < 60):
        return None, None
    elif (confidence < 0.80):
        return None, None

    # use cascading if block to determine the closest note to input frequency 
    # then call noteTuned() to determine if the note is tuned, sharp, or flat
    if (freq > tuningSetStringCutoffs[0] ): # string 0 detected
        stringIndex = 0
    elif (freq > tuningSetStringCutoffs[1]): # string 1 detected
        stringIndex = 1
    elif (freq > tuningSetStringCutoffs[2]): # string 2 detected
        stringIndex = 2
    elif (freq > tuningSetStringCutoffs[3]): # string 3 detected
        stringIndex = 3
    elif (freq > tuningSetStringCutoffs[4]): # string 4 detected
        stringIndex = 4
    else: # string 5 detected
        stringIndex = 5
    return noteTuned(freq, stringIndex)

# TODO: remove tuningSetNotes?
# The tuner only cares if its individual string is sharp, flat, or in-tune, it
# does not care what string it is on. Maybe keep tuningSetNotes for testing?

# compares the input frequency and string index with the reference values
def noteTuned(freq, stringIndex):
    if (freq < tuningSetFreqLowerLim[stringIndex]): # note is flat
        return tuningSetNotes[stringIndex], "flat"
        # turn motor to sharpen note
    elif (freq > tuningSetFreqUpperLim[stringIndex]): # note is sharp
        return tuningSetNotes[stringIndex], "sharp"
        # turn motor to flatten note
    else: # note is properly tune
        return tuningSetNotes[stringIndex], "in_tune"