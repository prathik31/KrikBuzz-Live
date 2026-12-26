package com.krikbuzz.team.controller;

import com.krikbuzz.team.dto.TeamRequest;
import com.krikbuzz.team.dto.TeamResponse;
import com.krikbuzz.team.service.TeamService;
import com.krikbuzz.common.dto.RemovalResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/teams")
public class TeamController {
    private final TeamService service;

    public TeamController(TeamService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public TeamResponse create(@Valid @RequestBody TeamRequest request) {
        return service.create(request);
    }

    @GetMapping
    public List<TeamResponse> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public TeamResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public TeamResponse update(@PathVariable Long id, @Valid @RequestBody TeamRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public RemovalResponse delete(@PathVariable Long id) {
        return service.delete(id);
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize("hasRole('ADMIN')")
    public void restore(@PathVariable Long id) {
        service.restore(id);
    }
}
