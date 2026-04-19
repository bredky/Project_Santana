package com.santana.remotebackend.device;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceInfoRepository extends JpaRepository<DeviceInfo, Long> {

    Optional<DeviceInfo> findByHostname(String hostname);

    Optional<DeviceInfo> findTopByOrderByRegisteredAtDesc();
}
