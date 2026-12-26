package com.krikbuzz.commentary;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{id}/commentary")
public class CommentaryController {
    private final CommentaryService service;

    public CommentaryController(CommentaryService service) {
        this.service = service;
    }

    @GetMapping
    public List<CommentaryResponse> forMatch(@PathVariable Long id,
                                             @RequestParam(defaultValue = "100") int limit) {
        return service.forMatch(id, limit);
    }
}
