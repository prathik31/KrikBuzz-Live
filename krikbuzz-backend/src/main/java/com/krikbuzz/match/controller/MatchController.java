package com.krikbuzz.match.controller;

import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.match.dto.MatchRequest;
import com.krikbuzz.match.dto.MatchResponse;
import com.krikbuzz.match.dto.MatchBallReplayListResponse;
import com.krikbuzz.match.dto.MatchScorecardResponse;
import com.krikbuzz.match.dto.MatchSummaryResponse;
import com.krikbuzz.match.dto.SimulationRequest;
import com.krikbuzz.match.dto.SimulationStatusResponse;
import com.krikbuzz.innings.dto.InningsResponse;
import com.krikbuzz.match.service.MatchService;
import com.krikbuzz.match.service.MatchQueryService;
import com.krikbuzz.match.service.MatchSimulatorService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class MatchController {
    private final MatchService service;
    private final MatchQueryService queryService;
    private final MatchSimulatorService simulatorService;

    public MatchController(MatchService service, MatchQueryService queryService,
                           MatchSimulatorService simulatorService) {
        this.service = service;
        this.queryService = queryService;
        this.simulatorService = simulatorService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public MatchResponse create(@Valid @RequestBody MatchRequest request) {
        return service.create(request);
    }

    @GetMapping
    public List<MatchResponse> list(@RequestParam(required = false) MatchStatus status) {
        return service.list(status);
    }

    @GetMapping("/live")
    public List<MatchResponse> live() {
        return service.list(MatchStatus.LIVE);
    }

    @GetMapping("/upcoming")
    public List<MatchResponse> upcoming() {
        return service.list(MatchStatus.SCHEDULED);
    }

    @GetMapping("/completed")
    public List<MatchResponse> completed() {
        return service.list(MatchStatus.COMPLETED);
    }

    @GetMapping("/{id}")
    public MatchResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/{id}/balls")
    public MatchBallReplayListResponse balls(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") long since
    ) {
        return queryService.replayBalls(id, since);
    }

    @GetMapping("/{id}/innings")
    public List<InningsResponse> innings(@PathVariable Long id) {
        return queryService.inningsForMatch(id);
    }

    @GetMapping("/{id}/scorecard")
    public MatchScorecardResponse scorecard(@PathVariable Long id) {
        return queryService.scorecard(id);
    }

    @GetMapping("/{id}/overs")
    public List<com.krikbuzz.ball.dto.OverSummary> overs(@PathVariable Long id) {
        return queryService.overs(id);
    }

    @GetMapping("/{id}/summary")
    public MatchSummaryResponse summary(@PathVariable Long id) {
        return queryService.summary(id);
    }

    @PostMapping("/{id}/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public SimulationStatusResponse simulate(
            @PathVariable Long id,
            @RequestParam(defaultValue = "3") int intervalSeconds
    ) {
        return simulatorService.start(id, intervalSeconds);
    }

    @PostMapping("/{id}/simulation/stop")
    @PreAuthorize("hasRole('ADMIN')")
    public SimulationStatusResponse stopSimulation(@PathVariable Long id) {
        return simulatorService.stop(id);
    }

    @GetMapping("/{id}/simulation/status")
    @PreAuthorize("hasRole('ADMIN')")
    public SimulationStatusResponse simulationStatus(@PathVariable Long id) {
        return simulatorService.status(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public MatchResponse update(@PathVariable Long id, @Valid @RequestBody MatchRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasRole('ADMIN')")
    public MatchResponse start(@PathVariable Long id) {
        return service.start(id);
    }

    @PostMapping("/{id}/abandon")
    @PreAuthorize("hasRole('ADMIN')")
    public MatchResponse abandon(@PathVariable Long id) {
        return service.abandon(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
