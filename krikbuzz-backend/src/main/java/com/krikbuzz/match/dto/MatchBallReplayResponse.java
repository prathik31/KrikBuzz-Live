package com.krikbuzz.match.dto;

public record MatchBallReplayResponse(
        Long seq,
        Integer innings,
        Integer over,
        Integer ball,
        String striker,
        String bowler,
        Integer runs,
        Integer wickets,
        String commentary
) {
}
