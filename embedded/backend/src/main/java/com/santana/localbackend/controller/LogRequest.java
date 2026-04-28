package com.santana.localbackend.controller;

/**
 * Request body for {@code POST /api/skeleton/logs}.
 *
 * @param deviceId stable identifier of the device emitting the log
 *                 (typically {@code "pi-001"} on the production unit)
 * @param message  free-form, single-line audit message
 */
public record LogRequest(String deviceId, String message) {}
