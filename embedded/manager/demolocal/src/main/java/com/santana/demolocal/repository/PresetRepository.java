package com.santana.remote.repository;

import com.santana.remote.model.Preset;  
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;  // val might not exist

public interface PresetRepository extends JpaRepository<Preset, Long> {
    Optional<Preset> findByName(String name);
}