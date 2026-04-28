package com.santana.localbackend.service;

/**
 * JSON snapshot returned by the Python core's {@code GET /status} endpoint.
 *
 * <p>{@link TuningService#getState()} polls this every two seconds and folds
 * the result into the dashboard-facing
 * {@link com.santana.localbackend.model.TuningState}. All non-{@code state}
 * fields are nullable because they are only populated once the audio loop
 * has produced a confident pitch estimate.</p>
 *
 * <p>Field names use {@code snake_case} to match the Python core's
 * Pydantic schema directly off the wire.</p>
 *
 * @param state         lifecycle state — one of {@code idle}, {@code tuning},
 *                      {@code done}, or {@code error}
 * @param current_hz    most recent detected pitch in Hz, or {@code null}
 * @param target_hz     active target frequency in Hz, or {@code null}
 * @param confidence    YIN confidence in {@code [0, 1]}, or {@code null}
 * @param string_index  zero-based string index under test, or {@code null}
 * @param detected_note note label corresponding to {@code current_hz}
 *                      (e.g. {@code "A2"}), or {@code null}
 * @param tuning_result one of {@code "flat"}, {@code "sharp"}, {@code "in_tune"},
 *                      {@code "waiting_for_signal"}, {@code "out_of_range"},
 *                      or {@code null}
 * @param hardware_mode active runtime mode — {@code "motor"},
 *                      {@code "listen_only"}, or {@code "mock"}
 * @param motor_enabled {@code true} if the servo is wired up and being
 *                      driven, {@code false} for listen-only/mock
 */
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
