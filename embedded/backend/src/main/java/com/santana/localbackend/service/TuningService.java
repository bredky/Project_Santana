package com.santana.localbackend.service;

import com.santana.localbackend.model.TuningState;
import com.santana.localbackend.model.TuningState.Status;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Locale;

/**
 * Service managing the lifecycle of a guitar tuning session.
 *
 * <p>Holds the current {@link TuningState} as a volatile singleton so that
 * concurrent reads from the state-polling endpoint always see the latest
 * value. Commands are forwarded to the Python Core FastAPI server so the
 * dashboard controls the actual tuning loop.</p>
 *
 * @see TuningState
 */
@Service
public class TuningService {

    private final RestTemplate restTemplate;
    private final String coreBaseUrl;
    private volatile TuningState currentState = TuningState.idle("No tuning session started.");

    @Autowired
    public TuningService(@Value("${core.base-url:http://localhost:8001}") String coreBaseUrl) {
        this(new RestTemplate(), coreBaseUrl);
    }

    public TuningService(RestTemplate restTemplate, String coreBaseUrl) {
        this.restTemplate = restTemplate;
        this.coreBaseUrl = stripTrailingSlash(coreBaseUrl);
    }

    /**
     * Begin tuning a specific guitar string.
     *
     * <p>Transitions the local state to {@link Status#ACTIVE}, then POSTs
     * {@code target_hz} and {@code string_index} to the Python Core's
     * {@code /tune} endpoint. If the core is unreachable the state moves
     * to {@link Status#ERROR}.</p>
     *
     * @param targetHz    target frequency in Hz
     * @param stringIndex zero-based string index (0–5)
     * @param stringLabel human-readable string name (e.g. "A2")
     * @param presetName  name of the active tuning preset
     * @return the updated {@link TuningState}
     */
    public synchronized TuningState start(double targetHz, int stringIndex,
                                          String stringLabel, String presetName) {
        try {
            restTemplate.postForEntity(
                    coreBaseUrl + "/tune",
                    new CoreTuneRequest(targetHz, stringIndex),
                    Void.class
            );
        } catch (RestClientException ex) {
            currentState = errorState(
                    targetHz,
                    stringIndex,
                    stringLabel,
                    presetName,
                    "Failed to start tuning: " + rootMessage(ex)
            );
            return currentState;
        }

        currentState = buildState(
                Status.ACTIVE,
                targetHz,
                stringIndex,
                stringLabel,
                presetName,
                "Tuning " + stringLabel + " to " + String.format("%.1f", targetHz) + " Hz (" + presetName + ")",
                null,
                null,
                null,
                null,
                null,
                null
        );
        return currentState;
    }

    /**
     * Stop the active tuning session and return to IDLE.
     *
     * <p>POSTs to the Python Core's {@code /stop} endpoint, then transitions
     * to IDLE. Safe to call even when already idle. If the core is unreachable
     * the state moves to {@link Status#ERROR}.</p>
     *
     * @return the updated {@link TuningState}
     */
    public synchronized TuningState stop() {
        try {
            restTemplate.postForEntity(coreBaseUrl + "/stop", null, Void.class);
        } catch (RestClientException ex) {
            currentState = errorState(
                    currentState.getTargetHz(),
                    currentState.getStringIndex(),
                    currentState.getStringLabel(),
                    currentState.getPresetName(),
                    "Failed to stop tuning: " + rootMessage(ex)
            );
            return currentState;
        }

        currentState = TuningState.idle("Tuning stopped by user.");
        return currentState;
    }

    /**
     * Return the current tuning state, merging live data from the Python Core.
     *
     * <p>GETs the Python Core's {@code /status} endpoint and folds
     * {@code current_hz} and {@code confidence} into the local state. If the
     * core is unreachable the state transitions to {@link Status#ERROR}.
     * Called by the frontend on a 2-second poll interval.</p>
     *
     * @return the live {@link TuningState}
     */
    public synchronized TuningState getState() {
        CoreTuningStatus coreStatus;
        try {
            coreStatus = restTemplate.getForObject(coreBaseUrl + "/status", CoreTuningStatus.class);
        } catch (RestClientException ex) {
            currentState = errorState(
                    currentState.getTargetHz(),
                    currentState.getStringIndex(),
                    currentState.getStringLabel(),
                    currentState.getPresetName(),
                    "Unable to reach tuning core: " + rootMessage(ex)
            );
            return currentState;
        }

        if (coreStatus == null || coreStatus.state() == null) {
            currentState = errorState(
                    currentState.getTargetHz(),
                    currentState.getStringIndex(),
                    currentState.getStringLabel(),
                    currentState.getPresetName(),
                    "Tuning core returned an invalid status response."
            );
            return currentState;
        }

        currentState = mapCoreStatus(coreStatus);
        return currentState;
    }

    private TuningState mapCoreStatus(CoreTuningStatus coreStatus) {
        double targetHz = coreStatus.target_hz() != null ? coreStatus.target_hz() : currentState.getTargetHz();
        int stringIndex = coreStatus.string_index() != null ? coreStatus.string_index() : currentState.getStringIndex();
        String stringLabel = currentState.getStringLabel();
        String presetName = currentState.getPresetName();
        Double currentHz = coreStatus.current_hz();
        Double confidence = coreStatus.confidence();
        String detectedNote = coreStatus.detected_note();
        String tuningResult = coreStatus.tuning_result();
        String hardwareMode = coreStatus.hardware_mode();
        Boolean motorEnabled = coreStatus.motor_enabled();

        return switch (coreStatus.state().toLowerCase(Locale.ROOT)) {
            case "tuning" -> buildState(
                    Status.ACTIVE,
                    targetHz,
                    stringIndex,
                    stringLabel,
                    presetName,
                    activeMessage(targetHz, stringLabel, presetName, currentHz, tuningResult, hardwareMode, motorEnabled),
                    currentHz,
                    confidence,
                    detectedNote,
                    tuningResult,
                    hardwareMode,
                    motorEnabled
            );
            case "done" -> buildState(
                    Status.IDLE,
                    targetHz,
                    stringIndex,
                    stringLabel,
                    presetName,
                    completionMessage(stringLabel, presetName, hardwareMode, motorEnabled),
                    currentHz,
                    confidence,
                    detectedNote,
                    tuningResult,
                    hardwareMode,
                    motorEnabled
            );
            case "idle" -> TuningState.idle(idleMessage());
            case "error" -> errorState(
                    targetHz,
                    stringIndex,
                    stringLabel,
                    presetName,
                    "Tuning core reported an error."
            );
            default -> errorState(
                    targetHz,
                    stringIndex,
                    stringLabel,
                    presetName,
                    "Unknown tuning core state: " + coreStatus.state()
            );
        };
    }

    private TuningState buildState(Status status, double targetHz, int stringIndex,
                                   String stringLabel, String presetName, String message,
                                   Double currentHz, Double confidence,
                                   String detectedNote, String tuningResult,
                                   String hardwareMode, Boolean motorEnabled) {
        TuningState state = new TuningState(
                status,
                targetHz,
                stringIndex,
                stringLabel,
                presetName,
                message
        );
        state.setCurrentHz(currentHz);
        state.setConfidence(confidence);
        state.setDetectedNote(detectedNote);
        state.setTuningResult(tuningResult);
        state.setHardwareMode(hardwareMode);
        state.setMotorEnabled(motorEnabled);
        return state;
    }

    private TuningState errorState(double targetHz, int stringIndex,
                                   String stringLabel, String presetName, String message) {
        return buildState(
                Status.ERROR,
                targetHz,
                stringIndex,
                stringLabel,
                presetName,
                message,
                currentState.getCurrentHz(),
                currentState.getConfidence(),
                currentState.getDetectedNote(),
                currentState.getTuningResult(),
                currentState.getHardwareMode(),
                currentState.getMotorEnabled()
        );
    }

    private String activeMessage(double targetHz, String stringLabel, String presetName,
                                 Double currentHz, String tuningResult,
                                 String hardwareMode, Boolean motorEnabled) {
        boolean listenOnly = isListenOnly(hardwareMode, motorEnabled);
        if ("in_tune".equals(tuningResult) && stringLabel != null) {
            String hz = currentHz != null ? " at " + String.format("%.2f", currentHz) + " Hz" : "";
            return stringLabel + " is in tune" + hz + ".";
        }
        if (stringLabel != null && presetName != null) {
            if (listenOnly) {
                return "Monitoring " + stringLabel + " at "
                        + String.format("%.1f", targetHz) + " Hz (" + presetName + ")";
            }
            return "Tuning " + stringLabel + " to "
                    + String.format("%.1f", targetHz) + " Hz (" + presetName + ")";
        }
        if (listenOnly) {
            return "Listening for pitch updates.";
        }
        return "Tuning in progress.";
    }

    private String completionMessage(String stringLabel, String presetName,
                                     String hardwareMode, Boolean motorEnabled) {
        boolean listenOnly = isListenOnly(hardwareMode, motorEnabled);
        if (stringLabel != null && presetName != null) {
            if (listenOnly) {
                return stringLabel + " is in tune (" + presetName + ")";
            }
            return "Tuning complete for " + stringLabel + " (" + presetName + ")";
        }
        if (listenOnly) {
            return "String is in tune.";
        }
        return "Tuning complete.";
    }

    private boolean isListenOnly(String hardwareMode, Boolean motorEnabled) {
        if ("listen_only".equalsIgnoreCase(hardwareMode)) {
            return true;
        }
        return motorEnabled != null && !motorEnabled;
    }

    private String idleMessage() {
        if (currentState.getStatus() == Status.IDLE && currentState.getMessage() != null) {
            return currentState.getMessage();
        }
        return "No tuning session started.";
    }

    private String rootMessage(Exception ex) {
        if (ex.getCause() != null && ex.getCause().getMessage() != null) {
            return ex.getCause().getMessage();
        }
        return ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
    }

    private String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
