package com.santana.remote.controller;

import com.santana.remote.model.Preset;
import com.santana.remote.repository.PresetRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/presets")
@CrossOrigin
public class PresetController {

    private final PresetRepository presetRepository;

    public PresetController (PresetRepository presetRepository) {
        this.presetRepository = presetRepository;
    }

    @GetMapping
    public List<Preset> getAllPresets() {
        return presetRepository.findAll();
    }

    @GetMapping("{id}")
    public Preset getById(@PathVariable Long id) {
        return service.getPresetById(id);
    }

    @GetMapping("/name/{name}")
    public Preset getByName(@PathVariable String name) {
        return service.getPresetByName(name);
    }
}