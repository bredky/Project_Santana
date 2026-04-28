package com.santana.localbackend.repository;

import com.santana.localbackend.model.Preset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Preset} entities.
 *
 * <p>Inherits {@code findAll}, {@code findById}, {@code save},
 * {@code deleteById}, and friends from {@link JpaRepository}; the
 * derived-query method below is the only one we have to declare.</p>
 */
public interface PresetRepository extends JpaRepository<Preset, Long> {

    /**
     * Look up a preset by its unique display name.
     *
     * @param name preset name (e.g. {@code "E Standard"})
     * @return the matching preset, or empty if none exists
     */
    Optional<Preset> findByName(String name);
}
