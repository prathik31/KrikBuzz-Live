package com.krikbuzz.player.controller;

import com.krikbuzz.player.dto.PlayerRequest;
import com.krikbuzz.player.dto.PlayerResponse;
import com.krikbuzz.player.service.PlayerService;
import com.krikbuzz.common.dto.RemovalResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class PlayerController {
    private final PlayerService service;

    public PlayerController(PlayerService service) {
        this.service = service;
    }

    @PostMapping("/api/players")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public PlayerResponse create(@Valid @RequestBody PlayerRequest request) {
        return service.create(request);
    }

    @GetMapping("/api/players")
    public List<PlayerResponse> list() {
        return service.list();
    }

    @GetMapping("/api/players/{id}")
    public PlayerResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/api/teams/{teamId}/players")
    public List<PlayerResponse> byTeam(@PathVariable Long teamId) {
        return service.byTeam(teamId);
    }

    @PutMapping("/api/players/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public PlayerResponse update(@PathVariable Long id, @Valid @RequestBody PlayerRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/api/players/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public RemovalResponse delete(@PathVariable Long id) {
        return service.delete(id);
    }

    @PostMapping("/api/players/{id}/restore")
    @PreAuthorize("hasRole('ADMIN')")
    public void restore(@PathVariable Long id) {
        service.restore(id);
    }
}
