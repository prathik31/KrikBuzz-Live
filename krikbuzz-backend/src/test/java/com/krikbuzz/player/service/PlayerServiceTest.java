package com.krikbuzz.player.service;

import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.player.entity.Player;
import com.krikbuzz.player.repository.PlayerRepository;
import com.krikbuzz.team.entity.Team;
import com.krikbuzz.team.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerServiceTest {
    @Mock
    private PlayerRepository players;
    @Mock
    private TeamRepository teams;
    @Mock
    private BallRepository balls;
    @InjectMocks
    private PlayerService service;

    @Test
    void archivesPlayerReferencedByBallHistoryInsteadOfDeletingIt() {
        Team team = new Team();
        team.setId(3L);
        Player player = new Player();
        player.setId(9L);
        player.setTeam(team);
        when(players.findById(9L)).thenReturn(Optional.of(player));
        when(balls.countByStrikerIdOrNonStrikerIdOrBowlerIdOrWicketPlayerId(9L, 9L, 9L, 9L))
                .thenReturn(1L);

        var result = service.delete(9L);

        assertTrue(result.archived());
        assertTrue(player.isArchived());
        verify(players, never()).delete(player);
    }
}
