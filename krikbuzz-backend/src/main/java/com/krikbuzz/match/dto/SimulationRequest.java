package com.krikbuzz.match.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record SimulationRequest(
        @Min(1) @Max(3600) Integer intervalSeconds
) {
    public int intervalOrDefault() {
        return intervalSeconds == null ? 3 : intervalSeconds;
    }
}
