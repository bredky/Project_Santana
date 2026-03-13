package com.santana.localbackend.controller;

import com.santana.localbackend.model.Preset;
import com.santana.localbackend.service.PresetService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/presets")
@CrossOrigin
public class PresetController {

    private final PresetService presetService;

    public PresetController(PresetService presetService) {  //Creates a presetService
        this.presetService = presetService;
    }

    @GetMapping
    public List<Preset> getAllPresets() {                   //Called automatically
        return presetService.getAllPresets();
    }

    @GetMapping("{id}")
    public Preset getById(@PathVariable Long id) {          //call /api/presets/id
        return presetService.getPresetById(id);
    }

    @GetMapping("/name/{name}")
    public Preset getByName(@PathVariable String name) {   //call api/presets/name/[name]
        return presetService.getPresetByName(name);
    }
}
