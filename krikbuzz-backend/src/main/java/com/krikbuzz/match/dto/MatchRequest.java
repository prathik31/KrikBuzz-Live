package com.krikbuzz.match.dto;

import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.enums.TossDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record MatchRequest(
        @NotBlank @Size(max = 150) String matchName,
        @NotNull @Positive Long teamAId,
        @NotNull @Positive Long teamBId,
        @NotBlank @Size(max = 150) String venue,
        @NotNull MatchType matchType,
        @NotNull @Positive Integer totalOvers,
        @NotNull @Positive Long tossWinnerId,
        @NotNull TossDecision tossDecision,
        LocalDateTime scheduledAt
) {
}
