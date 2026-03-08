package com.santana.demolocal.model;

public class TuningState {

    public enum Status { IDLE, ACTIVE, ERROR }

    private Status status = Status.IDLE;
    private double targetHz;
    private int stringIndex;
    private String stringLabel;
    private String presetName;
    private String message;

    public TuningState() {}

    public TuningState(Status status, double targetHz, int stringIndex,
                       String stringLabel, String presetName, String message) {
        this.status = status;
        this.targetHz = targetHz;
        this.stringIndex = stringIndex;
        this.stringLabel = stringLabel;
        this.presetName = presetName;
        this.message = message;
    }

    public static TuningState idle(String message) {
        TuningState s = new TuningState();
        s.status = Status.IDLE;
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
}
