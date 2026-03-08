package com.santana.demolocal.service;

import com.santana.demolocal.model.Preset;
import com.santana.demolocal.repository.PresetRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PresetService {

    private final PresetRepository repository;

    public PresetService(PresetRepository repository) {
        this.repository = repository;
    }

    public List<Preset> getAllPresets() {
        return repository.findAll();
    }

    public Preset getPresetById(Long id) {
        return repository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Preset not found: " + id));
    }

    public Preset getPresetByName(String name) {
        return repository.findByName(name)
                .orElseThrow(() ->
                        new RuntimeException("Preset not found: " + name));
    }
}
