package com.santana.localbackend.service;

import com.santana.localbackend.model.TuningState;
import com.santana.localbackend.model.TuningState.Status;
import org.springframework.stereotype.Service;

@Service
public class TuningService {

    private volatile TuningState currentState = TuningState.idle("No tuning session started.");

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

    public TuningState stop() {
        //TODO: add call to python core to stop tuning
        currentState = TuningState.idle("Tuning stopped by user.");
        return currentState;
    }

    public TuningState getState() {
        return currentState;
    }
}
