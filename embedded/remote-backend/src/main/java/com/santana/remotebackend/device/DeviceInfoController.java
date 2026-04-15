package com.santana.remotebackend.device;

import java.util.Optional;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/device")
public class DeviceInfoController {

    private final DeviceInfoRepository repo;

    public DeviceInfoController(DeviceInfoRepository repo) {
        this.repo = repo;
    }

    @PostMapping("/register")
    public ResponseEntity<DeviceInfo> register(@RequestBody DeviceRegisterRequest req) {
        if (req.getHostname() == null || req.getHostname().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if (req.getIp() == null || req.getIp().isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        int port = (req.getPort() != null) ? req.getPort() : 8081;

        Optional<DeviceInfo> existing = repo.findByHostname(req.getHostname());
        DeviceInfo device;
        if (existing.isPresent()) {
            device = existing.get();
            device.setIp(req.getIp());
            device.setPort(port);
        } else {
            device = new DeviceInfo(req.getHostname(), req.getIp(), port);
        }

        return ResponseEntity.ok(repo.save(device));
    }

    @GetMapping("/ip")
    public ResponseEntity<DeviceInfo> getByHostname(
            @RequestParam(required = false) String hostname) {
        Optional<DeviceInfo> device = (hostname != null && !hostname.isBlank())
                ? repo.findByHostname(hostname)
                : repo.findTopByOrderByRegisteredAtDesc();
        return device.map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
