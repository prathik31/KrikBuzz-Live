package com.krikbuzz.chat;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{id}/chat")
public class ChatController {
    private final ChatService service;

    public ChatController(ChatService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('FAN')")
    public ChatResponse send(@PathVariable Long id, @Valid @RequestBody ChatRequest request,
                             Authentication authentication) {
        return service.send(id, authentication.getName(), request);
    }

    @GetMapping
    public List<ChatResponse> history(@PathVariable Long id,
                                      @RequestParam(defaultValue = "100") int limit) {
        return service.history(id, limit);
    }
}
