package com.krikbuzz.match.dto;

import com.krikbuzz.ball.dto.BallResponse;
import com.krikbuzz.common.enums.InningsStatus;

public record MatchDeliveryEvent(
        Long matchId,
        Long inningsId,
        Long sequenceNumber,
        Integer overNumber,
        Integer ballNumber,
        Integer inningsNumber,
        String battingTeamName,
        BallResponse.PlayerSummary striker,
        BallResponse.PlayerSummary nonStriker,
        BallResponse.PlayerSummary bowler,
        Integer runs,
        Integer wickets,
        Integer currentScore,
        Integer legalBalls,
        Integer extras,
        InningsStatus inningsStatus,
        Long nextStrikerId,
        Long nextNonStrikerId,
        BallResponse.PlayerSummary currentStriker,
        BallResponse.PlayerSummary currentNonStriker,
        BallResponse delivery
) {
}
