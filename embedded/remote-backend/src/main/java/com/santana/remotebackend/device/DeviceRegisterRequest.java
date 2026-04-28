package com.santana.remotebackend.device;

/**
 * Request body for {@code POST /api/device/register}.
 *
 * <p>A plain DTO instead of a record because Spring's default Jackson setup
 * deserializes Java records by canonical-constructor order, which is more
 * fragile when fields evolve. Setters keep the wire format flexible.</p>
 */
public class DeviceRegisterRequest {

    /** Unique hostname identifying the registering device. */
    private String hostname;

    /** Current IP address the device is reachable at. */
    private String ip;

    /** Optional port; defaults to 8081 in {@link DeviceInfoController#register}. */
    private Integer port;

    public String getHostname() { return hostname; }
    public void setHostname(String hostname) { this.hostname = hostname; }

    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }

    public Integer getPort() { return port; }
    public void setPort(Integer port) { this.port = port; }
}
