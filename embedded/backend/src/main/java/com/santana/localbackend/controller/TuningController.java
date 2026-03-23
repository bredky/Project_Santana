package com.santana.localbackend.controller;

import com.santana.localbackend.model.TuningState;
import com.santana.localbackend.service.SkeletonLogService;
import com.santana.localbackend.service.TuningService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for guitar tuning operations.
 *
 * <p>Exposes endpoints under {@code /api/tuning} that the frontend dashboard
 * calls to start a tuning session, stop it, and poll the current state.
 * Every start/stop action also writes a {@link com.santana.localbackend.model.SkeletonLog}
 * entry so the Logs tab keeps a timestamped audit trail.</p>
 *
 * <h3>Endpoints</h3>
 * <ul>
 *   <li>{@code POST /api/tuning/start} — begin tuning a specific string</li>
 *   <li>{@code POST /api/tuning/stop}  — halt the active tuning session</li>
 *   <li>{@code GET  /api/tuning/state} — poll the current {@link TuningState}</li>
 * </ul>
 *
 * @see TuningService
 * @see TuningRequest
 * @see TuningState
 */
@RestController
@RequestMapping("/api/tuning")
public class TuningController {

    private final TuningService tuningService;
    private final SkeletonLogService logService;

    public TuningController(TuningService tuningService, SkeletonLogService logService) {
        this.tuningService = tuningService;
        this.logService = logService;
    }

    /**
     * Start a tuning session for a single guitar string.
     *
     * <p>Delegates to {@link TuningService#start} to transition the system into
     * {@link TuningState.Status#ACTIVE} state, then creates a log entry recording
     * the preset name, string label, and target frequency.</p>
     *
     * <p><b>Example request body:</b></p>
     * <pre>{@code
     * {
     *   "targetHz": 110.0,
     *   "stringIndex": 1,
     *   "presetName": "E Standard",
     *   "stringLabel": "A2"
     * }
     * }</pre>
     *
     * @param request a {@link TuningRequest} containing the target frequency,
     *                string index (0–5), preset name, and string label
     * @return 200 OK with the updated {@link TuningState} (status = ACTIVE)
     */
    @PostMapping("/start")
    public ResponseEntity<TuningState> start(@RequestBody TuningRequest request) {
        TuningState state = tuningService.start(
                request.targetHz(), request.stringIndex(),
                request.stringLabel(), request.presetName()
        );

        if (state.getStatus() == TuningState.Status.ACTIVE) {
            logService.createLog("pi-001",
                    "Tuning Started: " + request.presetName()
                    + " / String " + request.stringLabel()
                    + " / " + String.format("%.1f", request.targetHz()) + " Hz");
            return ResponseEntity.ok(state);
        }

        return ResponseEntity.status(502).body(state);
    }

    /**
     * Stop the active tuning session.
     *
     * <p>Transitions the system back to {@link TuningState.Status#IDLE} and
     * logs a "Tuning Stopped" event. Safe to call even if no session is active
     * (the state simply remains IDLE).</p>
     *
     * @return 200 OK with the updated {@link TuningState} (status = IDLE)
     */
    @PostMapping("/stop")
    public ResponseEntity<TuningState> stop() {
        TuningState state = tuningService.stop();

        if (state.getStatus() == TuningState.Status.ERROR) {
            logService.createLog("pi-001", "Tuning Stop Failed: " + state.getMessage());
            return ResponseEntity.status(502).body(state);
        }

        logService.createLog("pi-001", "Tuning Stopped by user");

        return ResponseEntity.ok(state);
    }

    /**
     * Poll the current tuning state.
     *
     * <p>Returns the live {@link TuningState} without side effects — no log
     * entries are created. The frontend calls this endpoint on a 2-second
     * interval to update the dashboard UI (status badge, current Hz, etc.).</p>
     *
     * @return 200 OK with the current {@link TuningState}
     */
    @GetMapping("/state")
    public ResponseEntity<TuningState> state() {
        return ResponseEntity.ok(tuningService.getState());
    }
}
