package com.santana.localbackend.controller;

/**
 * Immutable request body for {@code POST /api/tuning/start}.
 *
 * <p>Carries everything the tuning subsystem needs to begin a session:
 * the target frequency for the chosen string, which string it is, and
 * the name of the active preset (used for logging and PID gain lookup).</p>
 *
 * @param targetHz    target frequency in Hz (e.g. 110.0 for A2)
 * @param stringIndex zero-based string index (0 = low E, 5 = high E)
 * @param presetName  display name of the active tuning preset (e.g. "E Standard")
 * @param stringLabel human-readable string label shown in the UI (e.g. "A2")
 */
public record TuningRequest(double targetHz, int stringIndex, String presetName, String stringLabel) {}
