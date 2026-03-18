package com.santana.localbackend.service;

import java.util.Map;

import com.santana.localbackend.model.TuningState;
import com.santana.localbackend.model.TuningState.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Service managing the lifecycle of a guitar tuning session.
 *
 * <p>Holds the current {@link TuningState} as a volatile singleton so that
 * concurrent reads from the state-polling endpoint always see the latest
 * value. Each start/stop/getState call is forwarded to the Python Core
 * FastAPI server via {@link RestTemplate}. If the core is unreachable the
 * state transitions to {@link Status#ERROR}.</p>
 *
 * @see TuningState
 */
@Service
public class TuningService {

    private static final Logger log = LoggerFactory.getLogger(TuningService.class);

    private final RestTemplate restTemplate;

    @Value("${core.base-url:http://localhost:8001}")
    private String coreBaseUrl;

    private volatile TuningState currentState = TuningState.idle("No tuning session started.");

    public TuningService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Begin tuning a specific guitar string.
     *
     * <p>Transitions the local state to {@link Status#ACTIVE}, then POSTs
     * {@code target_hz} and {@code string_index} to the Python Core's
     * {@code /tune} endpoint. If the core is unreachable the state moves
     * to {@link Status#ERROR}.</p>
     *
     * @param targetHz    target frequency in Hz
     * @param stringIndex zero-based string index (0–5)
     * @param stringLabel human-readable string name (e.g. "A2")
     * @param presetName  name of the active tuning preset
     * @return the updated {@link TuningState}
     */
    public TuningState start(double targetHz, int stringIndex,
                             String stringLabel, String presetName) {
        currentState = new TuningState(
                Status.ACTIVE, targetHz, stringIndex,
                stringLabel, presetName,
                "Tuning " + stringLabel + " to " + String.format("%.1f", targetHz) + " Hz (" + presetName + ")"
        );

        try {
            String body = """
                    {"target_hz": %s, "string_index": %d}
                    """.formatted(targetHz, stringIndex);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            restTemplate.postForEntity(
                    coreBaseUrl + "/tune",
                    new HttpEntity<>(body, headers),
                    String.class
            );
        } catch (RestClientException e) { 
            log.error("Failed to reach Python Core /tune: {}", e.getMessage());
            currentState = TuningState.error(
                    "Python Core unreachable: " + e.getMessage()
            );
        }

        return currentState;
    }

    /**
     * Stop the active tuning session and return to IDLE.
     *
     * <p>POSTs to the Python Core's {@code /stop} endpoint, then transitions
     * to IDLE. Safe to call even when already idle. If the core is unreachable
     * the state moves to {@link Status#ERROR}.</p>
     *
     * @return the updated {@link TuningState}
     */
    public TuningState stop() {
        try {
            restTemplate.postForEntity(
                    coreBaseUrl + "/stop",
                    HttpEntity.EMPTY,
                    String.class
            );
            currentState = TuningState.idle("Tuning stopped by user.");
        } catch (RestClientException e) { 
            //note: maybe add a retry mechanism? the user should also be notified that the stop tuning failed, since this is a critical function
            log.error("Failed to stop tuning(python core): {}", e.getMessage());
            currentState = TuningState.error(
                    "Python Core unreachable: " + e.getMessage()
            );
        }
        return currentState;
    }

    /**
     * Return the current tuning state, merging live data from the Python Core.
     *
     * <p>GETs the Python Core's {@code /status} endpoint and folds
     * {@code current_hz} and {@code confidence} into the local state. If the
     * core is unreachable the state transitions to {@link Status#ERROR}.
     * Called by the frontend on a 2-second poll interval.</p>
     *
     * @return the live {@link TuningState}
     */
    @SuppressWarnings("unchecked")
    public TuningState getState() {
        if (currentState.getStatus() != Status.ACTIVE) {
            return currentState;
        }

        try {
            Map<String, Object> body = restTemplate.getForObject(
                    coreBaseUrl + "/status", Map.class
            );
            if (body != null) {
                Number hz = (Number) body.get("current_hz");
                Number conf = (Number) body.get("confidence");
                if (hz != null) {
                    currentState.setCurrentHz(hz.doubleValue());
                }
                if (conf != null) {
                    currentState.setConfidence(conf.doubleValue());
                }

                String coreState = (String) body.get("state");
                if ("done".equals(coreState)) {
                    currentState.setStatus(Status.IDLE);
                    currentState.setMessage("Tuning complete.");
                } else if ("error".equals(coreState)) {
                    currentState.setStatus(Status.ERROR);
                    currentState.setMessage("Python Core reported an error.");
                }
            }
        } catch (RestClientException e) {
            log.error("Failed to reach Python Core /status: {}", e.getMessage());
            currentState = TuningState.error(
                    "Python Core unreachable: " + e.getMessage()
            );
        }

        return currentState;
    }
}
