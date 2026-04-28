package com.santana.remotebackend.device;

import java.util.Optional;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for tracking which IP/port each registered device is reachable at.
 *
 * <p>Predates the move to a static reserved IP and is kept for forward-compatibility
 * if devices ever need to advertise a dynamic address again. The frontend no longer
 * relies on these endpoints, but the contract is preserved for tooling and future
 * field deployments where the Pi might roam between networks.</p>
 *
 * <p>Both endpoints are permit-all in {@code SecurityConfig} so a device that has
 * never authenticated can still register itself.</p>
 */
@RestController
@RequestMapping("/api/device")
public class DeviceInfoController {

    private final DeviceInfoRepository repo;

    /**
     * @param repo repository that owns the {@code device_info} table
     */
    public DeviceInfoController(DeviceInfoRepository repo) {
        this.repo = repo;
    }

    /**
     * Upsert the IP and port for a device identified by hostname.
     *
     * <p>If a row already exists for the hostname its IP/port are updated in
     * place; otherwise a new row is created. Port defaults to 8081 when the
     * request body omits it. Returns 400 if hostname or IP is blank.</p>
     *
     * @param req registration body with hostname, IP, and optional port
     * @return 200 with the persisted {@link DeviceInfo}, or 400 on validation failure
     */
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

    /**
     * Look up the most recent IP/port for a device.
     *
     * <p>If {@code hostname} is omitted the most recently registered device is
     * returned, which is useful when a single Pi is in play and the caller does
     * not yet know its hostname.</p>
     *
     * @param hostname optional hostname filter
     * @return 200 with the matching {@link DeviceInfo}, or 404 if none registered
     */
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
