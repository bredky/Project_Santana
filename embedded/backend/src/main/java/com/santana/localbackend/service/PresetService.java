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

    public Preset updatePreset(Long id, Preset updated) {
        Preset existing = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Preset not found: " + id));
        existing.setName(updated.getName());
        existing.setString5(updated.getString5());
        existing.setString4(updated.getString4());
        existing.setString3(updated.getString3());
        existing.setString2(updated.getString2());
        existing.setString1(updated.getString1());
        existing.setString0(updated.getString0());
        return repository.save(existing);
    }

    public void deletePreset(Long id) {
        repository.deleteById(id);
    }
}
