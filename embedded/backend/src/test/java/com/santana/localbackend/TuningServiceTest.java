package com.santana.localbackend;

import com.santana.localbackend.model.TuningState;
import com.santana.localbackend.model.TuningState.Status;
import com.santana.localbackend.service.CoreTuneRequest;
import com.santana.localbackend.service.CoreTuningStatus;
import com.santana.localbackend.service.TuningService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class TuningServiceTest {

    private RestTemplate restTemplate;
    private TuningService service;

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        service = new TuningService(restTemplate, "http://localhost:8001");
    }

    /**
     * no tuning session started
     * 
     * Expect: getState returns IDLE, message indicates no session
     */
    @Test
    void initialState_isIdle() {
        when(restTemplate.getForObject(
                "http://localhost:8001/status",
                CoreTuningStatus.class
        )).thenReturn(new CoreTuningStatus("idle", null, null, null, null, null, null, null, null));

        TuningState state = service.getState();
        assertEquals(Status.IDLE, state.getStatus());
        assertEquals("No tuning session started.", state.getMessage());
    }

    /**
     * start() is called with valid params
     * 
     * Expect: POST request sent to python, service transitions to ACTIVE
     */
    @Test
    void start_postsToPythonCoreAndSetsActiveStatus() {
        when(restTemplate.postForEntity(
                eq("http://localhost:8001/tune"),
                eq(new CoreTuneRequest(110.0, 1)),
                eq(Void.class)
        )).thenReturn(ResponseEntity.ok().build());

        TuningState result = service.start(110.0, 1, "A", "E Standard");

        assertEquals(Status.ACTIVE, result.getStatus());
        verify(restTemplate).postForEntity(
                "http://localhost:8001/tune",
                new CoreTuneRequest(110.0, 1),
                Void.class
        );
    }

    /**
     * start() is called
     * 
     * Expect: target frequency is stored in returned state
     */
    @Test
    void start_setsTargetHz() {
        TuningState result = service.start(82.41, 0, "E2", "E Standard");
        assertEquals(82.41, result.getTargetHz(), 0.001);
    }

    /**
     * start() is called with string metadata
     * 
     * Expect: string index, label, and preset are preserved
     */
    @Test
    void start_setsStringFields() {
        TuningState result = service.start(146.83, 2, "D", "E Standard");
        assertEquals(2, result.getStringIndex());
        assertEquals("D", result.getStringLabel());
        assertEquals("E Standard", result.getPresetName());
    }

    /**
     * start() builds user-facing message
     * 
     * Expect: message is formatted consistently
     */
    @Test
    void start_formatsMessageCorrectly() {
        TuningState result = service.start(329.63, 5, "E4", "E Standard");
        assertEquals("Tuning E4 to 329.6 Hz (E Standard)", result.getMessage());
    }

    /**
     * Tuning is active and backend reports live values
     * 
     * Expect, getState() reflects currentHz, targetHz, confidence, status remains ACTIVE
     */
    @Test
    void start_updatesGetState() {
        when(restTemplate.postForEntity(anyString(), any(), eq(Void.class)))
                .thenReturn(ResponseEntity.ok().build());
        when(restTemplate.getForObject(
                "http://localhost:8001/status",
                CoreTuningStatus.class
        )).thenReturn(new CoreTuningStatus("tuning", 109.7, 110.0, 0.96, 1, "A", "flat", "listen_only", false));

        service.start(110.0, 1, "A", "E Standard");
        TuningState current = service.getState();

        assertEquals(Status.ACTIVE, current.getStatus());
        assertEquals(110.0, current.getTargetHz(), 0.001);
        assertEquals(109.7, current.getCurrentHz(), 0.001);
        assertEquals(0.96, current.getConfidence(), 0.001);
        assertEquals("A", current.getDetectedNote());
        assertEquals("flat", current.getTuningResult());
        assertEquals("listen_only", current.getHardwareMode());
        assertFalse(current.getMotorEnabled());
    }

    /**
     * stop() is called after tuning
     * 
     * Expect: POST/stop is sent, state transitions to IDLE
     */
    @Test
    void stop_returnsIdleStatus() {
        when(restTemplate.postForEntity(anyString(), any(), eq(Void.class)))
                .thenReturn(ResponseEntity.ok().build());
        service.start(110.0, 1, "A", "E Standard");
        TuningState result = service.stop();

        assertEquals(Status.IDLE, result.getStatus());
        verify(restTemplate).postForEntity("http://localhost:8001/stop", null, Void.class);
    }

    /**
     * stop() is called
     * 
     * Expect: user-facing message reflects stop action
     */
    @Test
    void stop_setsStoppedMessage() {
        when(restTemplate.postForEntity(anyString(), any(), eq(Void.class)))
                .thenReturn(ResponseEntity.ok().build());

        service.start(110.0, 1, "A", "E Standard");
        TuningState result = service.stop();
        assertEquals("Tuning stopped by user.", result.getMessage());
    }

    /**
     * stop() is called and backend reports idle
     * 
     * Expect: getState() reflects IDLE
     */
    @Test
    void stop_updatesGetState() {
        when(restTemplate.postForEntity(anyString(), any(), eq(Void.class)))
                .thenReturn(ResponseEntity.ok().build());
        when(restTemplate.getForObject(
                "http://localhost:8001/status",
                CoreTuningStatus.class
        )).thenReturn(new CoreTuningStatus("idle", null, null, null, null, null, null, null, null));

        service.start(110.0, 1, "A", "E Standard");
        service.stop();
        TuningState current = service.getState();
        assertEquals(Status.IDLE, current.getStatus());
    }

    /**
     * stop() is called while already idle
     * 
     * Expect: state remains IDLE, no error occurs
     */
    @Test
    void stop_whenAlreadyIdle_remainsIdle() {
        when(restTemplate.postForEntity("http://localhost:8001/stop", null, Void.class))
                .thenReturn(ResponseEntity.ok().build());

        TuningState result = service.stop();
        assertEquals(Status.IDLE, result.getStatus());
        assertEquals("Tuning stopped by user.", result.getMessage());
    }

    /**
     * multiple start/stop cycles occur
     * 
     * Expect: state transitions correctly, new sessions overwrite previous
     */
    @Test
    void multipleStartStop_cyclesCorrectly() {
        when(restTemplate.postForEntity(anyString(), any(), eq(Void.class)))
                .thenReturn(ResponseEntity.ok().build());
        when(restTemplate.getForObject(
                "http://localhost:8001/status",
                CoreTuningStatus.class
        )).thenReturn(
                new CoreTuningStatus("tuning", 109.8, 110.0, 0.95, 1, "A", "flat", "motor", true),
                new CoreTuningStatus("idle", null, null, null, null, null, null, null, null),
                new CoreTuningStatus("tuning", 82.3, 82.41, 0.94, 0, "E2", "flat", "listen_only", false),
                new CoreTuningStatus("tuning", 82.4, 82.41, 0.96, 0, "E2", "in_tune", "listen_only", false),
                new CoreTuningStatus("idle", null, null, null, null, null, null, null, null)
        );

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

    /**
     * start() is called multiple times consecutively
     * 
     * Expect: new call overwrites previous tuning state
     */
    @Test
    void consecutiveStarts_overwriteState() {
        when(restTemplate.postForEntity(anyString(), any(), eq(Void.class)))
                .thenReturn(ResponseEntity.ok().build());
        when(restTemplate.getForObject(
                "http://localhost:8001/status",
                CoreTuningStatus.class
        )).thenReturn(new CoreTuningStatus("tuning", 82.3, 82.41, 0.95, 0, "E2", "flat", "listen_only", false));

        service.start(110.0, 1, "A", "E Standard");
        service.start(82.41, 0, "E2", "Drop D");

        TuningState current = service.getState();
        assertEquals(82.41, current.getTargetHz(), 0.001);
        assertEquals("E2", current.getStringLabel());
        assertEquals("Drop D", current.getPresetName());
    }

    /**
     * Python core is unavailable during start()
     * 
     * Expect: service returns ERROR, message indicates failure
     */
    @Test
    void start_returnsErrorWhenPythonCoreIsUnavailable() {
        when(restTemplate.postForEntity(
                eq("http://localhost:8001/tune"),
                eq(new CoreTuneRequest(110.0, 1)),
                eq(Void.class)
        )).thenThrow(new RestClientException("Connection refused"));

        TuningState result = service.start(110.0, 1, "A", "E Standard");

        assertEquals(Status.ERROR, result.getStatus());
        assertTrue(result.getMessage().contains("Failed to start tuning"));
    }

    /**
     * python core reports done
     * 
     * Expect: service maps to IDLE, completion message generated
     */
    @Test
    void getState_mapsDoneToIdle() {
        when(restTemplate.postForEntity(anyString(), any(), eq(Void.class)))
                .thenReturn(ResponseEntity.ok().build());
        when(restTemplate.getForObject(
                "http://localhost:8001/status",
                CoreTuningStatus.class
        )).thenReturn(new CoreTuningStatus("done", 110.02, 110.0, 0.99, 1, "A", "in_tune", "listen_only", false));

        service.start(110.0, 1, "A", "E Standard");
        TuningState current = service.getState();

        assertEquals(Status.IDLE, current.getStatus());
        assertEquals("A is in tune (E Standard)", current.getMessage());
        assertEquals(110.02, current.getCurrentHz(), 0.001);
    }

    @Test
    void getState_mapsListenOnlyModeToMonitoringMessage() {
        when(restTemplate.postForEntity(anyString(), any(), eq(Void.class)))
                .thenReturn(ResponseEntity.ok().build());
        when(restTemplate.getForObject(
                "http://localhost:8001/status",
                CoreTuningStatus.class
        )).thenReturn(new CoreTuningStatus("tuning", 146.5, 146.83, 0.91, 2, "D", "sharp", "listen_only", false));

        service.start(146.83, 2, "D", "E Standard");
        TuningState current = service.getState();

        assertEquals(Status.ACTIVE, current.getStatus());
        assertEquals("Monitoring D at 146.8 Hz (E Standard)", current.getMessage());
        assertEquals("sharp", current.getTuningResult());
        assertEquals("listen_only", current.getHardwareMode());
        assertFalse(current.getMotorEnabled());
    }
}
