package com.santana.remotebackend.logs;

/**
 * Data Transfer Object (DTO) representing the request body for the {@code POST /api/logs/sync} endpoint.
 *
 * <p>Carries the minimum information needed to create a {@link DeviceLog} entry in the remote database:
 * the originating device's ID and the log message text. Deserialized from JSON by Spring MVC.</p>
 */
public class DeviceLogSyncRequest {

    /** Identifier of the device sending the log (e.g., {@code "pi-001"}). */
    private String deviceId;

    /** The log message content to be archived in the remote database. */
    private String message;

    /**
     * Returns the device identifier.
     *
     * @return the device ID string
     */
    public String getDeviceId() { return deviceId; }

    /**
     * Sets the device identifier.
     *
     * @param deviceId the device ID string
     */
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    /**
     * Returns the log message.
     *
     * @return the message content
     */
    public String getMessage() { return message; }

    /**
     * Sets the log message.
     *
     * @param message the message content
     */
    public void setMessage(String message) { this.message = message; }
}
