package com.krikbuzz.prediction;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{id}")
public class PredictionController {
    private final PredictionService service;

    public PredictionController(PredictionService service) {
        this.service = service;
    }

    @PostMapping("/predictions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('FAN')")
    public PredictionResponse submit(@PathVariable Long id, @Valid @RequestBody PredictionRequest request,
                                     Authentication authentication) {
        return service.submit(id, authentication.getName(), request);
    }

    @GetMapping("/predictions/me")
    @PreAuthorize("hasRole('FAN')")
    public List<PredictionResponse> mine(@PathVariable Long id, Authentication authentication) {
        return service.mine(id, authentication.getName());
    }

    @GetMapping("/leaderboard")
    public LeaderboardResponse leaderboard(@PathVariable Long id) {
        return service.leaderboard(id);
    }
}
