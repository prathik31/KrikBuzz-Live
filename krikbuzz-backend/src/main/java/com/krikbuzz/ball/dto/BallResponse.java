package com.krikbuzz.ball.dto;

import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.WicketType;

import java.time.LocalDateTime;

public record BallResponse(
        Long id,
        Long matchId,
        Long inningsId,
        Long sequenceNumber,
        Integer overNumber,
        Integer ballNumber,
        PlayerSummary striker,
        PlayerSummary nonStriker,
        PlayerSummary bowler,
        Integer batsmanRuns,
        Integer extraRuns,
        Integer totalRuns,
        ExtraType extraType,
        WicketType wicketType,
        PlayerSummary wicketPlayer,
        Boolean legalDelivery,
        String commentary,
        LocalDateTime createdAt
) {
    public record PlayerSummary(Long id, String fullName) {
    }
}
