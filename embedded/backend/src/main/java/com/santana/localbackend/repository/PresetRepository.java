package com.santana.localbackend.repository;

import com.santana.localbackend.model.Preset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PresetRepository extends JpaRepository<Preset, Long> {

    //findAll executes SELECT * FROM Presets

    //findById 

    Optional<Preset> findByName(String name);
}
