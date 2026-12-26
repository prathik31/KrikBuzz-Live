package com.krikbuzz.innings.dto;

public record InningsScoreResponse(
        InningsResponse innings,
        String overs,
        Double runRate,
        Integer target
) {
}
