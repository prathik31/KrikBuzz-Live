package com.krikbuzz.match.dto;

public record SimulationStatusResponse(Long matchId, boolean running, Integer intervalSeconds) {
}
