package com.santana.remotebackend.logs;
//Data transfer object for syncing logs from devices to backend
public class DeviceLogSyncRequest {
    private String deviceId;
    private String message;

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
