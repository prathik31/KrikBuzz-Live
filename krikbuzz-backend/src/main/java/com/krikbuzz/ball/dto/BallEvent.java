package com.krikbuzz.ball.dto;

import com.krikbuzz.common.enums.InningsStatus;

public record BallEvent(
        Long matchId,
        Long inningsId,
        Long sequenceNumber,
        Integer overNumber,
        Integer ballNumber,
        Integer runs,
        Integer wickets,
        Integer currentScore,
        InningsStatus inningsStatus,
        Long nextStrikerId,
        Long nextNonStrikerId
) {
}
