package com.krikbuzz.match.dto;

import com.krikbuzz.innings.dto.InningsResponse;

import java.util.List;

public record MatchSummaryResponse(
        MatchResponse match,
        List<InningsResponse> innings,
        String result
) {
}
