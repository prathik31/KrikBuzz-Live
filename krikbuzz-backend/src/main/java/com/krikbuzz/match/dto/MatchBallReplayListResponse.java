package com.krikbuzz.match.dto;

import java.util.List;

public record MatchBallReplayListResponse(List<MatchBallReplayResponse> balls) {
    public MatchBallReplayListResponse {
        balls = List.copyOf(balls);
    }
}
