package com.krikbuzz.prediction;

import java.time.LocalDateTime;

public record PredictionResponse(
        Long id,
        Long matchId,
        Integer innings,
        Integer over,
        String bucket,
        String actualBucket,
        Integer points,
        boolean locked,
        LocalDateTime createdAt,
        LocalDateTime scoredAt
) {
}
