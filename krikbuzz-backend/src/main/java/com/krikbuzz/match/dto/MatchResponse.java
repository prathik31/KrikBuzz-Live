package com.krikbuzz.match.dto;

import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.enums.TossDecision;

import java.time.LocalDateTime;

public record MatchResponse(
        Long id,
        String matchName,
        TeamSummary teamA,
        TeamSummary teamB,
        String venue,
        MatchType matchType,
        Integer totalOvers,
        TeamSummary tossWinner,
        TossDecision tossDecision,
        TeamSummary winnerTeam,
        String resultSummary,
        MatchStatus status,
        LocalDateTime scheduledAt,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        LocalDateTime createdAt
) {
    public record TeamSummary(Long id, String teamName, String shortName) {
    }
}
