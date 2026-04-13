package com.santana.remotebackend.device;

public class DeviceRegisterRequest {

    private String hostname;
    private String ip;
    private Integer port;

    public String getHostname() { return hostname; }
    public void setHostname(String hostname) { this.hostname = hostname; }

    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }

    public Integer getPort() { return port; }
    public void setPort(Integer port) { this.port = port; }
}
