package com.santana.demolocal;

import com.santana.demolocal.model.TuningState;
import com.santana.demolocal.model.TuningState.Status;
import com.santana.demolocal.service.TuningService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link TuningService}.
 * No Spring context needed — this is a plain POJO singleton.
 */
class TuningServiceTest {

    private TuningService service;

    @BeforeEach
    void setUp() {
        service = new TuningService();
    }

    // ── Initial State ──────────────────────────────────────

    @Test
    void initialState_isIdle() {
        TuningState state = service.getState();
        assertEquals(Status.IDLE, state.getStatus());
        assertEquals("No tuning session started.", state.getMessage());
    }

    // ── start() ────────────────────────────────────────────

    @Test
    void start_setsActiveStatus() {
        TuningState result = service.start(110.0, 1, "A", "E Standard");
        assertEquals(Status.ACTIVE, result.getStatus());
    }

    @Test
    void start_setsTargetHz() {
        TuningState result = service.start(82.41, 0, "E2", "E Standard");
        assertEquals(82.41, result.getTargetHz(), 0.001);
    }

    @Test
    void start_setsStringFields() {
        TuningState result = service.start(146.83, 2, "D", "E Standard");
        assertEquals(2, result.getStringIndex());
        assertEquals("D", result.getStringLabel());
        assertEquals("E Standard", result.getPresetName());
    }

    @Test
    void start_formatsMessageCorrectly() {
        TuningState result = service.start(329.63, 5, "E4", "E Standard");
        assertEquals("Tuning E4 to 329.6 Hz (E Standard)", result.getMessage());
    }

    @Test
    void start_updatesGetState() {
        service.start(110.0, 1, "A", "E Standard");
        TuningState current = service.getState();
        assertEquals(Status.ACTIVE, current.getStatus());
        assertEquals(110.0, current.getTargetHz(), 0.001);
    }

    @Test
    void start_withDropDPreset() {
        TuningState result = service.start(73.42, 0, "E2", "Drop D");
        assertEquals("Tuning E2 to 73.4 Hz (Drop D)", result.getMessage());
        assertEquals("Drop D", result.getPresetName());
    }

    // ── stop() ─────────────────────────────────────────────

    @Test
    void stop_returnsIdleStatus() {
        service.start(110.0, 1, "A", "E Standard");
        TuningState result = service.stop();
        assertEquals(Status.IDLE, result.getStatus());
    }

    @Test
    void stop_setsStoppedMessage() {
        service.start(110.0, 1, "A", "E Standard");
        TuningState result = service.stop();
        assertEquals("Tuning stopped by user.", result.getMessage());
    }

    @Test
    void stop_updatesGetState() {
        service.start(110.0, 1, "A", "E Standard");
        service.stop();
        TuningState current = service.getState();
        assertEquals(Status.IDLE, current.getStatus());
    }

    @Test
    void stop_whenAlreadyIdle_remainsIdle() {
        TuningState result = service.stop();
        assertEquals(Status.IDLE, result.getStatus());
        assertEquals("Tuning stopped by user.", result.getMessage());
    }

    // ── State Transitions ──────────────────────────────────

    @Test
    void multipleStartStop_cyclesCorrectly() {
        service.start(110.0, 1, "A", "E Standard");
        assertEquals(Status.ACTIVE, service.getState().getStatus());

        service.stop();
        assertEquals(Status.IDLE, service.getState().getStatus());

        service.start(82.41, 0, "E2", "Drop D");
        assertEquals(Status.ACTIVE, service.getState().getStatus());
        assertEquals("Drop D", service.getState().getPresetName());

        service.stop();
        assertEquals(Status.IDLE, service.getState().getStatus());
    }

    @Test
    void consecutiveStarts_overwriteState() {
        service.start(110.0, 1, "A", "E Standard");
        service.start(82.41, 0, "E2", "Drop D");

        TuningState current = service.getState();
        assertEquals(82.41, current.getTargetHz(), 0.001);
        assertEquals("E2", current.getStringLabel());
        assertEquals("Drop D", current.getPresetName());
    }
}
