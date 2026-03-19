package com.santana.localbackend;

import java.util.Map;

import com.santana.localbackend.model.TuningState;
import com.santana.localbackend.model.TuningState.Status;
import com.santana.localbackend.service.TuningService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TuningServiceTest {

    @Mock
    private RestTemplate restTemplate;

    private TuningService service;

    @BeforeEach
    void setUp() {
        service = new TuningService(restTemplate);
        ReflectionTestUtils.setField(service, "coreBaseUrl", "http://localhost:8000");
    }

    // --- start() ---

    @Test
    void start_postsToCoreTuneEndpoint() {
        when(restTemplate.postForEntity(eq("http://localhost:8000/tune"), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));

        service.start(110.0, 1, "A", "E Standard");

        verify(restTemplate).postForEntity(
                eq("http://localhost:8000/tune"), any(), eq(String.class)
        );
    }

    @Test
    void start_setsActiveStatus() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));

        TuningState result = service.start(110.0, 1, "A", "E Standard");
        assertEquals(Status.ACTIVE, result.getStatus());
    }

    @Test
    void start_setsTargetHz() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));

        TuningState result = service.start(82.41, 0, "E2", "E Standard");
        assertEquals(82.41, result.getTargetHz(), 0.001);
    }

    @Test
    void start_setsStringFields() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));

        TuningState result = service.start(146.83, 2, "D", "E Standard");
        assertEquals(2, result.getStringIndex());
        assertEquals("D", result.getStringLabel());
        assertEquals("E Standard", result.getPresetName());
    }

    @Test
    void start_formatsMessageCorrectly() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));

        TuningState result = service.start(329.63, 5, "E4", "E Standard");
        assertEquals("Tuning E4 to 329.6 Hz (E Standard)", result.getMessage());
    }

    @Test
    void start_setsErrorWhenCoreUnreachable() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenThrow(new ResourceAccessException("Connection refused"));

        TuningState result = service.start(110.0, 1, "A", "E Standard");
        assertEquals(Status.ERROR, result.getStatus());
        assertTrue(result.getMessage().contains("Python Core unreachable"));
    }

    // --- stop() ---

    @Test
    void stop_postsToCoreStopEndpoint() {
        when(restTemplate.postForEntity(eq("http://localhost:8000/stop"), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));

        service.stop();

        verify(restTemplate).postForEntity(
                eq("http://localhost:8000/stop"), any(), eq(String.class)
        );
    }

    @Test
    void stop_returnsIdleStatus() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));

        // Start first so we're ACTIVE
        service.start(110.0, 1, "A", "E Standard");
        TuningState result = service.stop();
        assertEquals(Status.IDLE, result.getStatus());
        assertEquals("Tuning stopped by user.", result.getMessage());
    }

    @Test
    void stop_setsErrorWhenCoreUnreachable() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenThrow(new ResourceAccessException("Connection refused"));

        TuningState result = service.stop();
        assertEquals(Status.ERROR, result.getStatus());
        assertTrue(result.getMessage().contains("Python Core unreachable"));
    }

    // --- getState() ---

    @Test
    void getState_returnsIdleWithoutCallingCore() {
        TuningState state = service.getState();
        assertEquals(Status.IDLE, state.getStatus());
        verifyNoInteractions(restTemplate);
    }

    @SuppressWarnings("unchecked")
    @Test
    void getState_mergesCurrentHzAndConfidence() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));
        service.start(110.0, 1, "A", "E Standard");

        Map<String, Object> coreStatus = Map.of(
                "state", "tuning",
                "current_hz", 109.5,
                "confidence", 0.92,
                "target_hz", 110.0
        );
        when(restTemplate.getForObject(eq("http://localhost:8000/status"), any(Class.class)))
                .thenReturn(coreStatus);

        TuningState state = service.getState();
        assertEquals(Status.ACTIVE, state.getStatus());
        assertEquals(109.5, state.getCurrentHz(), 0.001);
        assertEquals(0.92, state.getConfidence(), 0.001);
    }

    @SuppressWarnings("unchecked")
    @Test
    void getState_transitionsToIdleWhenCoreDone() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));
        service.start(110.0, 1, "A", "E Standard");

        Map<String, Object> coreStatus = Map.of(
                "state", "done",
                "current_hz", 110.0,
                "confidence", 0.98
        );
        when(restTemplate.getForObject(eq("http://localhost:8000/status"), any(Class.class)))
                .thenReturn(coreStatus);

        TuningState state = service.getState();
        assertEquals(Status.IDLE, state.getStatus());
        assertEquals("Tuning complete.", state.getMessage());
    }

    @SuppressWarnings("unchecked")
    @Test
    void getState_setsErrorWhenCoreUnreachable() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));
        service.start(110.0, 1, "A", "E Standard");

        when(restTemplate.getForObject(anyString(), any(Class.class)))
                .thenThrow(new ResourceAccessException("Connection refused"));

        TuningState state = service.getState();
        assertEquals(Status.ERROR, state.getStatus());
        assertTrue(state.getMessage().contains("Python Core unreachable"));
    }

    // --- lifecycle cycling ---

    @Test
    void multipleStartStop_cyclesCorrectly() {
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));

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
        when(restTemplate.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(new ResponseEntity<>("{}", HttpStatus.OK));

        service.start(110.0, 1, "A", "E Standard");
        service.start(82.41, 0, "E2", "Drop D");

        TuningState current = service.getState();
        assertEquals(82.41, current.getTargetHz(), 0.001);
        assertEquals("E2", current.getStringLabel());
        assertEquals("Drop D", current.getPresetName());
    }
}
