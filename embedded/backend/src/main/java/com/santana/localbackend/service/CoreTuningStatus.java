package com.santana.localbackend.service;

public record CoreTuningStatus(
        String state,
        Double current_hz,
        Double target_hz,
        Double confidence,
        Integer string_index,
        String detected_note,
        String tuning_result,
        String hardware_mode,
        Boolean motor_enabled
) {}
