package com.krikbuzz.ball.dto;

public record BowlingScorecardRow(
        Long playerId,
        String playerName,
        Integer legalBalls,
        Integer runsConceded,
        Integer wickets,
        Double economyRate,
        Integer maidens
) {
}
