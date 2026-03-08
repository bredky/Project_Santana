package com.santana.demolocal.controller;

import com.santana.demolocal.model.TuningState;
import com.santana.demolocal.service.SkeletonLogService;
import com.santana.demolocal.service.TuningService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tuning")
public class TuningController {

    private final TuningService tuningService;
    private final SkeletonLogService logService;

    public TuningController(TuningService tuningService, SkeletonLogService logService) {
        this.tuningService = tuningService;
        this.logService = logService;
    }

    @PostMapping("/start")
    public ResponseEntity<TuningState> start(@RequestBody TuningRequest request) {
        TuningState state = tuningService.start(
                request.targetHz(), request.stringIndex(),
                request.stringLabel(), request.presetName()
        );

        logService.createLog("pi-001",
                "Tuning Started: " + request.presetName()
                + " / String " + request.stringLabel()
                + " / " + String.format("%.1f", request.targetHz()) + " Hz");

        return ResponseEntity.ok(state);
    }

    // POST with no request body — stops the current tuning session
    @PostMapping("/stop")
    public ResponseEntity<TuningState> stop() {
        TuningState state = tuningService.stop();

        logService.createLog("pi-001", "Tuning Stopped by user");

        return ResponseEntity.ok(state);
    }

    @GetMapping("/state")
    public ResponseEntity<TuningState> state() {
        return ResponseEntity.ok(tuningService.getState());
    }
}
