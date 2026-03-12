package com.santana.remote.controller;

import com.santana.remote.model.Preset;
import com.santana.remote.repository.PresetRepository;

import main.java.com.santana.demolocal.service.PresetService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/presets")
@CrossOrigin
public class PresetController {

    private final PresetService service;

    public PresetController (PresetService service) {
        this.service = service;
    }

    @GetMapping
    public List<Preset> getAll() {  // Calls Service
        return service.getAllPresets();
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