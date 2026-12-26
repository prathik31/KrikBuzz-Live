package com.krikbuzz.team.dto;

import java.time.LocalDateTime;

public record TeamResponse(
        Long id,
        String teamName,
        String shortName,
        String country,
        String logoUrl,
        LocalDateTime createdAt,
        boolean archived
) {
}
