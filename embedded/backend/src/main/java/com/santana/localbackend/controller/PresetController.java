package com.santana.localbackend.controller;

import com.santana.localbackend.model.Preset;
import com.santana.localbackend.service.PresetService;
import org.springframework.web.bind.annotation.*;
import java.util.Optional;


import java.util.List;

@RestController
@RequestMapping("/api/presets")
@CrossOrigin
public class PresetController {

    private final PresetService presetService;

    /**
     * Assigns a presetService to the controller.
     * @param presetService
     */
    public PresetController(PresetService presetService) { 
        this.presetService = presetService;
    }

    /**
     * Automatically Calls the assigned presetService to get all presets.
     * @return a list of preset objects
     */
    @GetMapping
    public List<Preset> getAllPresets() {                   //Called automatically
        return presetService.getAllPresets();
    }

    /**
     * gets preset by ID
     * @param id id of desired preset
     * @return a single preset object
     */
    @GetMapping("{id}")
    public Optional<Preset> getById(@PathVariable Long id) {          //call /api/presets/id
        return presetService.getPresetById(id);
    }

    /**
     * gets prese by name
     * @param name name of desired preset
     * @return a single preset object
     */
    @GetMapping("/name/{name}")
    public Optional<Preset> getByName(@PathVariable String name) {   //call api/presets/name/[name]
        return presetService.getPresetByName(name);
    }

    /**
     * Creates a new preset
     * @param preset the preset object to save
     * @return the saved preset with its generated id
     */
    @PostMapping
    public Preset createPreset(@RequestBody Preset preset) {
        return presetService.savePreset(preset);
    }

    /**
     * Updates an existing preset
     * @param id the preset id
     * @param preset the updated preset data
     * @return the updated preset
     */
    @PutMapping("{id}")
    public Preset updatePreset(@PathVariable Long id, @RequestBody Preset preset) {
        return presetService.updatePreset(id, preset);
    }

    /**
     * Deletes a preset by id
     * @param id the preset id to delete
     */
    @DeleteMapping("{id}")
    public void deletePreset(@PathVariable Long id) {
        presetService.deletePreset(id);
    }
}
