package com.krikbuzz.ball.dto;

import java.util.List;

public record OverSummary(
        Long inningsId,
        Integer overNumber,
        Integer runs,
        Integer wickets,
        Integer legalBalls,
        List<BallResponse> balls
) {
}
