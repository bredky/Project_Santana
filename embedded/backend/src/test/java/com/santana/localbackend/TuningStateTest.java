package com.santana.localbackend;

import com.santana.localbackend.model.TuningState;
import com.santana.localbackend.model.TuningState.Status;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TuningStateTest {

    @Test
    void defaultConstructor_setsIdleStatus() {
        TuningState state = new TuningState();
        assertEquals(Status.IDLE, state.getStatus());
        assertEquals(0.0, state.getTargetHz());
        assertEquals(0, state.getStringIndex());
        assertNull(state.getStringLabel());
        assertNull(state.getPresetName());
        assertNull(state.getMessage());
    }

    @Test
    void parameterizedConstructor_setsAllFields() {
        TuningState state = new TuningState(
                Status.ACTIVE, 110.0, 1, "A", "E Standard", "Tuning A to 110.0 Hz"
        );

        assertEquals(Status.ACTIVE, state.getStatus());
        assertEquals(110.0, state.getTargetHz(), 0.001);
        assertEquals(1, state.getStringIndex());
        assertEquals("A", state.getStringLabel());
        assertEquals("E Standard", state.getPresetName());
        assertEquals("Tuning A to 110.0 Hz", state.getMessage());
    }

    @Test
    void idleFactory_returnsIdleStateWithMessage() {
        TuningState state = TuningState.idle("Stopped.");
        assertEquals(Status.IDLE, state.getStatus());
        assertEquals("Stopped.", state.getMessage());
        assertEquals(0.0, state.getTargetHz());
        assertEquals(0, state.getStringIndex());
        assertNull(state.getStringLabel());
        assertNull(state.getPresetName());
    }

    @Test
    void settersUpdateFields() {
        TuningState state = new TuningState();

        state.setStatus(Status.ERROR);
        state.setTargetHz(329.63);
        state.setStringIndex(5);
        state.setStringLabel("E4");
        state.setPresetName("Drop D");
        state.setMessage("Error occurred");
        state.setDetectedNote("E4");
        state.setTuningResult("sharp");
        state.setHardwareMode("listen_only");
        state.setMotorEnabled(false);

        assertEquals(Status.ERROR, state.getStatus());
        assertEquals(329.63, state.getTargetHz(), 0.001);
        assertEquals(5, state.getStringIndex());
        assertEquals("E4", state.getStringLabel());
        assertEquals("Drop D", state.getPresetName());
        assertEquals("Error occurred", state.getMessage());
        assertEquals("E4", state.getDetectedNote());
        assertEquals("sharp", state.getTuningResult());
        assertEquals("listen_only", state.getHardwareMode());
        assertFalse(state.getMotorEnabled());
    }

    @Test
    void statusEnum_containsExpectedValues() {
        Status[] values = Status.values();
        assertEquals(3, values.length);
        assertEquals(Status.IDLE, Status.valueOf("IDLE"));
        assertEquals(Status.ACTIVE, Status.valueOf("ACTIVE"));
        assertEquals(Status.ERROR, Status.valueOf("ERROR"));
    }
}
