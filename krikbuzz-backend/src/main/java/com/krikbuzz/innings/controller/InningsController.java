package com.krikbuzz.innings.controller;

import com.krikbuzz.ball.dto.BallEvent;
import com.krikbuzz.ball.dto.BallResponse;
import com.krikbuzz.ball.dto.BattingScorecardRow;
import com.krikbuzz.ball.dto.BowlingScorecardRow;
import com.krikbuzz.ball.dto.DeliveryRequest;
import com.krikbuzz.innings.dto.InningsScoreResponse;
import com.krikbuzz.match.service.MatchQueryService;
import com.krikbuzz.scoring.service.ScoringService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/innings")
public class InningsController {
    private final MatchQueryService queryService;
    private final ScoringService scoringService;

    public InningsController(MatchQueryService queryService, ScoringService scoringService) {
        this.queryService = queryService;
        this.scoringService = scoringService;
    }

    @GetMapping("/{id}/balls")
    public List<BallResponse> balls(@PathVariable Long id) {
        return queryService.balls(id);
    }

    @PostMapping("/{id}/balls")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public BallEvent recordBall(@PathVariable Long id, @Valid @RequestBody DeliveryRequest request) {
        return scoringService.recordDelivery(id, request);
    }

    @GetMapping("/{id}/score")
    public InningsScoreResponse score(@PathVariable Long id) {
        return queryService.score(id);
    }

    @GetMapping("/{id}/batting-scorecard")
    public List<BattingScorecardRow> batting(@PathVariable Long id) {
        return queryService.batting(id);
    }

    @GetMapping("/{id}/bowling-scorecard")
    public List<BowlingScorecardRow> bowling(@PathVariable Long id) {
        return queryService.bowling(id);
    }
}
