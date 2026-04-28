package com.santana.localbackend.service;

/**
 * JSON body sent to the Python core's {@code POST /tune} endpoint.
 *
 * <p>Field names use {@code snake_case} on purpose: the Python core is
 * the canonical schema and Pydantic enforces this naming on the wire,
 * so the Java side mirrors it to avoid a custom Jackson naming strategy.</p>
 *
 * @param target_hz    desired fundamental frequency in Hz
 * @param string_index zero-based string index (0 = high E4, 5 = low E2)
 */
public record CoreTuneRequest(double target_hz, int string_index) {}
