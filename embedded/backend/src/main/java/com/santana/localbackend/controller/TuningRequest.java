package com.santana.localbackend.controller;

public record TuningRequest(double targetHz, int stringIndex, String presetName, String stringLabel) {}
