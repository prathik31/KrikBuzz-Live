package com.krikbuzz.innings.dto;

import com.krikbuzz.ball.dto.BattingScorecardRow;
import com.krikbuzz.ball.dto.BowlingScorecardRow;

import java.util.List;

public record InningsScorecardResponse(
        InningsScoreResponse score,
        List<BattingScorecardRow> batting,
        List<BowlingScorecardRow> bowling
) {
}
