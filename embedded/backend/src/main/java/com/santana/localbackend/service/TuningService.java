package com.santana.localbackend.service;

import com.santana.localbackend.model.TuningState;
import com.santana.localbackend.model.TuningState.Status;
import org.springframework.stereotype.Service;

/**
 * Service managing the lifecycle of a guitar tuning session.
 *
 * <p>Holds the current {@link TuningState} as a volatile singleton so that
 * concurrent reads from the state-polling endpoint always see the latest
 * value. Currently the start/stop methods only update local state; a future
 * change (see {@code //TODO} markers) will add {@code RestTemplate} calls to
 * the Python Core FastAPI server to actually drive the motor.</p>
 *
 * @see TuningState
 */
@Service
public class TuningService {

    private volatile TuningState currentState = TuningState.idle("No tuning session started.");

    /**
     * Begin tuning a specific guitar string.
     *
     * <p>Transitions the state to {@link TuningState.Status#ACTIVE} and records
     * which string, preset, and target frequency are in play. The returned
     * state is also what the dashboard receives via the controller.</p>
     *
     * @param targetHz    target frequency in Hz
     * @param stringIndex zero-based string index (0–5)
     * @param stringLabel human-readable string name (e.g. "A2")
     * @param presetName  name of the active tuning preset
     * @return the updated {@link TuningState} with status ACTIVE
     */
    public TuningState start(double targetHz, int stringIndex,
                             String stringLabel, String presetName) {
        currentState = new TuningState(
                Status.ACTIVE, targetHz, stringIndex,
                stringLabel, presetName,
                "Tuning " + stringLabel + " to " + String.format("%.1f", targetHz) + " Hz (" + presetName + ")"
        );
        //TODO: add call to python core to start tuning
        return currentState;
    }

    /**
     * Stop the active tuning session and return to IDLE.
     *
     * <p>Safe to call even when already idle — the state simply stays IDLE.</p>
     *
     * @return the updated {@link TuningState} with status IDLE
     */
    public TuningState stop() {
        //TODO: add call to python core to stop tuning
        currentState = TuningState.idle("Tuning stopped by user.");
        return currentState;
    }

    /**
     * Return the current tuning state without side effects.
     *
     * <p>Called by the frontend on a 2-second poll interval.</p>
     *
     * @return the live {@link TuningState}
     */
    public TuningState getState() {
        return currentState;
    }
}
