package com.santana.localbackend.service;

import com.santana.localbackend.model.Preset;
import com.santana.localbackend.repository.PresetRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class PresetService {

    private final PresetRepository repository;

    public PresetService(PresetRepository repository) { //create reposityory
        this.repository = repository;
    }

    public List<Preset> getAllPresets() {               //called automatically
        return repository.findAll();
    }

    public Optional<Preset> getPresetById(Long id) {
        return repository.findById(id);
    }

    public Optional<Preset> getPresetByName(String name) {
        return repository.findByName(name);
    }

    public Preset savePreset(Preset preset) {
        return repository.save(preset);
    }
}
