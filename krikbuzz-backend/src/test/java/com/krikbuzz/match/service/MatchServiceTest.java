package com.krikbuzz.match.service;

import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.enums.TossDecision;
import com.krikbuzz.common.exception.InvalidMatchStateException;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.repository.MatchRepository;
import com.krikbuzz.team.entity.Team;
import com.krikbuzz.team.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchServiceTest {
    @Mock
    private MatchRepository matches;
    @Mock
    private TeamRepository teams;
    @Mock
    private InningsRepository innings;
    @Mock
    private BallRepository balls;
    @InjectMocks
    private MatchService service;

    @Test
    void startsMatchWithBattingTeamSelectedByTossDecision() {
        Team teamA = team(1L);
        Team teamB = team(2L);
        Match match = match(teamA, teamB);
        match.setTossWinner(teamB);
        match.setTossDecision(TossDecision.BOWL);
        when(matches.findByIdForUpdate(50L)).thenReturn(Optional.of(match));

        var response = service.start(50L);

        ArgumentCaptor<Innings> captor = ArgumentCaptor.forClass(Innings.class);
        verify(innings).save(captor.capture());
        assertEquals(teamA.getId(), captor.getValue().getBattingTeam().getId());
        assertEquals(teamB.getId(), captor.getValue().getBowlingTeam().getId());
        assertEquals(MatchStatus.LIVE, response.status());
    }

    @Test
    void preventsStartingTheSameMatchTwice() {
        Match match = match(team(1L), team(2L));
        match.setTossWinner(match.getTeamA());
        match.setTossDecision(TossDecision.BAT);
        when(matches.findByIdForUpdate(50L)).thenReturn(Optional.of(match));
        service.start(50L);

        assertThrows(InvalidMatchStateException.class, () -> service.start(50L));
    }

    private Match match(Team teamA, Team teamB) {
        Match match = new Match();
        match.setId(50L);
        match.setTeamA(teamA);
        match.setTeamB(teamB);
        match.setStatus(MatchStatus.SCHEDULED);
        match.setMatchType(MatchType.T20);
        match.setMatchName("Match");
        match.setTotalOvers(20);
        match.setVenue("Ground");
        return match;
    }

    private Team team(Long id) {
        Team team = new Team();
        team.setId(id);
        team.setTeamName("Team " + id);
        team.setShortName("T" + id);
        return team;
    }
}
