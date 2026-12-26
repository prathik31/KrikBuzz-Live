package com.krikbuzz.assistant;

import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.dto.MatchScorecardResponse;
import com.krikbuzz.match.service.MatchQueryService;
import com.krikbuzz.match.service.MatchService;
import com.krikbuzz.team.entity.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchQuestionServiceTest {
    @Mock
    private MatchService matches;
    @Mock
    private MatchQueryService queries;
    @Mock
    private InningsRepository innings;
    @Mock
    private BallRepository balls;

    private MatchQuestionService service;

    @BeforeEach
    void setUp() {
        service = new MatchQuestionService(matches, queries, innings, balls);
        when(queries.scorecard(6L)).thenReturn(new MatchScorecardResponse(null, List.of()));
    }

    @Test
    void calculatesCurrentScoreFromThePersistedInningsState() {
        when(innings.findFirstByMatchIdAndStatusOrderByInningsNumberDesc(6L, InningsStatus.IN_PROGRESS))
                .thenReturn(Optional.of(currentInnings()));

        assertEquals("Tigers are 48/2 after 7.3 overs.", service.ask(6L, "What is the current score?").answer());
    }

    @Test
    void refusesQuestionsOutsideTheSupportedMatchData() {
        when(innings.findFirstByMatchIdAndStatusOrderByInningsNumberDesc(6L, InningsStatus.IN_PROGRESS))
                .thenReturn(Optional.empty());
        when(innings.findByMatchIdOrderByInningsNumberAsc(6L)).thenReturn(List.of());

        assertEquals("I don't have enough match data to answer that question.",
                service.ask(6L, "What will the final score be?").answer());
    }

    private Innings currentInnings() {
        Team batting = new Team();
        batting.setTeamName("Tigers");
        Innings innings = new Innings();
        innings.setId(2L);
        innings.setInningsNumber(1);
        innings.setBattingTeam(batting);
        innings.setTotalRuns(48);
        innings.setTotalWickets(2);
        innings.setLegalBalls(45);
        innings.setStatus(InningsStatus.IN_PROGRESS);
        return innings;
    }
}
