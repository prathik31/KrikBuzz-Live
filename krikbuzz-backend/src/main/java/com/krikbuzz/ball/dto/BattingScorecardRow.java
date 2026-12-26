package com.krikbuzz.ball.dto;

public record BattingScorecardRow(
        Long playerId,
        String playerName,
        Integer runs,
        Integer ballsFaced,
        Integer fours,
        Integer sixes,
        Double strikeRate,
        String dismissal
) {
}
