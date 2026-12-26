package com.krikbuzz.match.dto;

import com.krikbuzz.innings.dto.InningsScorecardResponse;

import java.util.List;

public record MatchScorecardResponse(
        MatchResponse match,
        List<InningsScorecardResponse> innings
) {
}
