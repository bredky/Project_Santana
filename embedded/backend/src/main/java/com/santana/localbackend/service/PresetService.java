package com.santana.localbackend.service;

import com.santana.localbackend.model.Preset;
import com.santana.localbackend.repository.PresetRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Service layer for guitar tuning presets.
 *
 * <p>Backs the dashboard's Custom Tunings tab. CRUD operations are delegated
 * to {@link PresetRepository}; the only non-trivial behaviour lives in
 * {@link #updatePreset(Long, Preset)}, which copies the mutable fields off
 * the request body onto the managed entity so JPA emits an {@code UPDATE}
 * instead of an {@code INSERT}.</p>
 *
 * <p>Default presets ("E Standard", "Drop D", etc.) are seeded by
 * {@code init.sql} and protected from deletion by frontend rules.</p>
 */
@Service
public class PresetService {

    private final PresetRepository repository;

    /**
     * @param repository repository used for persisting and querying presets
     */
    public PresetService(PresetRepository repository) {
        this.repository = repository;
    }

    /**
     * @return every preset on this device, in insertion order
     */
    public List<Preset> getAllPresets() {
        return repository.findAll();
    }

    /**
     * Look up a preset by its primary key.
     *
     * @param id preset id
     * @return the matching preset, or empty if no row exists
     */
    public Optional<Preset> getPresetById(Long id) {
        return repository.findById(id);
    }

    /**
     * Look up a preset by its display name.
     *
     * <p>Names are unique in the {@code preset} table, so at most one row
     * is ever returned. Used by the frontend when applying a preset by
     * label rather than by id.</p>
     *
     * @param name preset name (e.g. {@code "E Standard"})
     * @return the matching preset, or empty if no row exists
     */
    public Optional<Preset> getPresetByName(String name) {
        return repository.findByName(name);
    }

    /**
     * Insert a new preset.
     *
     * @param preset transient {@link Preset} carrying name and six string frequencies
     * @return the saved preset, populated with the generated id
     */
    public Preset savePreset(Preset preset) {
        return repository.save(preset);
    }

    /**
     * Update an existing preset's name and per-string frequencies.
     *
     * <p>The id in the path is the source of truth — any id on
     * {@code updated} is ignored. If no row exists with the given id a
     * {@link RuntimeException} is thrown so the controller returns 500;
     * this is a deliberate fail-fast since the dashboard never calls
     * update with an unknown id.</p>
     *
     * @param id      primary key of the row to update
     * @param updated request body containing the new field values
     * @return the persisted preset after the update
     */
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

    /**
     * Delete a preset by id. No-op if no row exists with that id.
     *
     * @param id primary key of the row to delete
     */
    public void deletePreset(Long id) {
        repository.deleteById(id);
    }
}
