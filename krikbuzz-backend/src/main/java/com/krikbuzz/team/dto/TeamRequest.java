package com.krikbuzz.team.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TeamRequest(
        @NotBlank @Size(max = 120) String teamName,
        @NotBlank @Size(max = 12) String shortName,
        @NotBlank @Size(max = 100) String country,
        @Size(max = 500) String logoUrl
) {
}
