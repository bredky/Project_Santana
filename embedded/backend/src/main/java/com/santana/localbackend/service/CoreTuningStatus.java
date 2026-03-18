package com.santana.localbackend.service;

public record CoreTuningStatus(
        String state,
        Double current_hz,
        Double target_hz,
        Double confidence,
        Integer string_index
) {}
