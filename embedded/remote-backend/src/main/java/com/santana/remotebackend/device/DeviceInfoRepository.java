package com.santana.remotebackend.device;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link DeviceInfo} entries.
 *
 * <p>Inherits standard CRUD operations from {@link JpaRepository}; the two
 * derived queries below cover the only lookups the device controller needs.</p>
 */
public interface DeviceInfoRepository extends JpaRepository<DeviceInfo, Long> {

    /**
     * @param hostname unique device hostname
     * @return matching device record, or empty if none registered
     */
    Optional<DeviceInfo> findByHostname(String hostname);

    /**
     * @return the most recently registered device record, or empty if the table is empty
     */
    Optional<DeviceInfo> findTopByOrderByRegisteredAtDesc();
}
