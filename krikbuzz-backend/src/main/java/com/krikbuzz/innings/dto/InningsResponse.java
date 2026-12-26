package com.krikbuzz.innings.dto;

import com.krikbuzz.common.enums.InningsStatus;

import java.time.LocalDateTime;

public record InningsResponse(
        Long id,
        Long matchId,
        Integer inningsNumber,
        Long battingTeamId,
        String battingTeamName,
        Long bowlingTeamId,
        String bowlingTeamName,
        Integer totalRuns,
        Integer totalWickets,
        Integer legalBalls,
        Integer extras,
        InningsStatus status,
        LocalDateTime startedAt,
        LocalDateTime completedAt
) {
}
