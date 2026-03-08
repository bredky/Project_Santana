package com.santana.demolocal.repository;

import com.santana.demolocal.model.Preset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PresetRepository extends JpaRepository<Preset, Long> {

    Optional<Preset> findByName(String name);
}
