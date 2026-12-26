package com.krikbuzz.assistant;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{id}/ask")
@PreAuthorize("hasAnyRole('FAN', 'ADMIN')")
public class MatchQuestionController {
    private final MatchQuestionService service;

    public MatchQuestionController(MatchQuestionService service) {
        this.service = service;
    }

    @PostMapping
    public AskResponse ask(@PathVariable Long id, @Valid @RequestBody AskRequest request) {
        return service.ask(id, request.question().trim());
    }
}
