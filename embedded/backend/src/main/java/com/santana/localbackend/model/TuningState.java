package com.santana.localbackend.model;

/**
 * Represents the current state of a tuning session.
 *
 * <p>Returned as JSON by every {@code /api/tuning/*} endpoint. The frontend
 * uses the {@link #status} field to drive the UI (show spinner while ACTIVE,
 * display error banner on ERROR, etc.).</p>
 *
 * <p>Fields such as {@code targetHz}, {@code stringIndex}, and {@code presetName}
 * are only meaningful when status is {@link Status#ACTIVE}. The {@code currentHz}
 * and {@code confidence} fields are populated from the Python Core's
 * {@code /status} response once the tuning loop is running.</p>
 */
public class TuningState {

    /**
     * Lifecycle states for a tuning session.
     *
     * <ul>
     *   <li>{@link #IDLE}   — no session running; waiting for user action</li>
     *   <li>{@link #ACTIVE} — motor is spinning, PID loop is running</li>
     *   <li>{@link #ERROR}  — something went wrong (e.g. Python Core unreachable)</li>
     * </ul>
     */
    public enum Status { IDLE, ACTIVE, ERROR }

    private Status status = Status.IDLE;
    private double targetHz;
    private int stringIndex;
    private String stringLabel;
    private String presetName;
    private String message;
    private Double currentHz;
    private Double confidence;

    /** Default constructor — creates an empty state (used by Jackson deserialization). */
    public TuningState() {}

    /**
     * Full constructor for creating a fully populated tuning state.
     *
     * @param status      lifecycle status (IDLE, ACTIVE, ERROR)
     * @param targetHz    target frequency in Hz for the current string
     * @param stringIndex zero-based index of the string being tuned (0–5)
     * @param stringLabel human-readable label (e.g. "A2")
     * @param presetName  name of the active tuning preset
     * @param message     status message displayed on the dashboard
     */
    public TuningState(Status status, double targetHz, int stringIndex,
                       String stringLabel, String presetName, String message) {
        this.status = status;
        this.targetHz = targetHz;
        this.stringIndex = stringIndex;
        this.stringLabel = stringLabel;
        this.presetName = presetName;
        this.message = message;
    }

    /**
     * Factory method for creating an IDLE state with a descriptive message.
     *
     * @param message reason for being idle (e.g. "Tuning stopped by user.")
     * @return a new {@link TuningState} with status {@link Status#IDLE}
     */
    public static TuningState idle(String message) {
        TuningState s = new TuningState();
        s.status = Status.IDLE;
        s.message = message;
        return s;
    }

    /**
     * Factory method for creating an ERROR state with a descriptive message.
     *
     * @param message description of the error (e.g. "Python Core unreachable")
     * @return a new {@link TuningState} with status {@link Status#ERROR}
     */
    public static TuningState error(String message) {
        TuningState s = new TuningState();
        s.status = Status.ERROR;
        s.message = message;
        return s;
    }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public double getTargetHz() { return targetHz; }
    public void setTargetHz(double targetHz) { this.targetHz = targetHz; }
    public int getStringIndex() { return stringIndex; }
    public void setStringIndex(int stringIndex) { this.stringIndex = stringIndex; }
    public String getStringLabel() { return stringLabel; }
    public void setStringLabel(String stringLabel) { this.stringLabel = stringLabel; }
    public String getPresetName() { return presetName; }
    public void setPresetName(String presetName) { this.presetName = presetName; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Double getCurrentHz() { return currentHz; }
    public void setCurrentHz(Double currentHz) { this.currentHz = currentHz; }
    public Double getConfidence() { return confidence; }
    public void setConfidence(Double confidence) { this.confidence = confidence; }
}
