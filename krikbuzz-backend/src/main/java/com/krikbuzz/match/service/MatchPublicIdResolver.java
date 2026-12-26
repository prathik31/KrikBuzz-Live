package com.krikbuzz.match.service;

import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.match.repository.MatchPublicAliasRepository;
import org.springframework.stereotype.Service;

@Service
public class MatchPublicIdResolver {
    private final MatchPublicAliasRepository aliases;

    public MatchPublicIdResolver(MatchPublicAliasRepository aliases) {
        this.aliases = aliases;
    }

    public Long resolve(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            throw new ResourceNotFoundException("Match was not found");
        }
        if ("demo".equalsIgnoreCase(publicId)) {
            return aliases.findByPublicId("demo")
                    .map(alias -> alias.getMatch().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Demo match is not ready"));
        }
        try {
            long id = Long.parseLong(publicId);
            if (id < 1) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException exception) {
            throw new ResourceNotFoundException("Match " + publicId + " was not found");
        }
    }
}
