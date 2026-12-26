package com.krikbuzz.match.service;

import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.exception.InvalidMatchStateException;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.dto.SimulationStatusResponse;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.player.entity.Player;
import com.krikbuzz.player.repository.PlayerRepository;
import com.krikbuzz.scoring.service.ScoringService;
import com.krikbuzz.team.entity.Team;
import com.krikbuzz.ball.repository.BallRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchSimulatorServiceTest {
    @Mock
    private MatchService matchService;
    @Mock
    private InningsRepository inningsRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private BallRepository ballRepository;
    @Mock
    private ScoringService scoringService;

    private MatchSimulatorService service;

    @AfterEach
    void closeExecutor() {
        if (service != null) {
            service.shutdown();
        }
    }

    @Test
    void doesNotStartDuplicateSimulationForSameMatch() {
        Match match = new Match();
        match.setId(7L);
        match.setStatus(MatchStatus.LIVE);
        match.setMatchType(MatchType.T20);
        Team batting = team(1L);
        Team bowling = team(2L);
        Innings innings = new Innings();
        innings.setId(8L);
        innings.setMatch(match);
        innings.setBattingTeam(batting);
        innings.setBowlingTeam(bowling);
        innings.setStatus(InningsStatus.IN_PROGRESS);
        when(matchService.requireMatch(7L)).thenReturn(match);
        when(inningsRepository.findFirstByMatchIdAndStatusOrderByInningsNumberDesc(
                7L, InningsStatus.IN_PROGRESS)).thenReturn(Optional.of(innings));
        when(playerRepository.findByTeamIdOrderByIdAsc(1L))
                .thenReturn(List.of(player(1L, batting), player(2L, batting)));
        when(playerRepository.findByTeamIdOrderByIdAsc(2L))
                .thenReturn(List.of(player(3L, bowling)));

        service = new MatchSimulatorService(matchService, inningsRepository, playerRepository,
                ballRepository, scoringService);

        SimulationStatusResponse status = service.start(7L, 3600);

        assertTrue(status.running());
        assertThrows(InvalidMatchStateException.class, () -> service.start(7L, 3600));
        service.stop(7L);
        assertFalse(service.status(7L).running());
    }

    private Team team(Long id) {
        Team team = new Team();
        team.setId(id);
        return team;
    }

    private Player player(Long id, Team team) {
        Player player = new Player();
        player.setId(id);
        player.setTeam(team);
        return player;
    }
}
