package com.krikbuzz.team.service;

import com.krikbuzz.common.exception.DuplicateResourceException;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.repository.MatchRepository;
import com.krikbuzz.player.repository.PlayerRepository;
import com.krikbuzz.team.entity.Team;
import com.krikbuzz.team.dto.TeamRequest;
import com.krikbuzz.team.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamServiceTest {
    @Mock
    private TeamRepository teams;
    @Mock
    private MatchRepository matches;
    @Mock
    private InningsRepository innings;
    @Mock
    private PlayerRepository players;
    @InjectMocks
    private TeamService service;

    @Test
    void rejectsDuplicateTeamNameOrShortNameBeforeSaving() {
        when(teams.existsByTeamNameIgnoreCaseOrShortNameIgnoreCase("Krikbuzz", "KB"))
                .thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> service.create(new TeamRequest("Krikbuzz", "KB", "India", null)));

        verify(teams, never()).save(any());
    }

    @Test
    void archivesTeamUsedInMatchHistoryInsteadOfDeletingIt() {
        Team team = new Team();
        team.setId(7L);
        when(teams.findById(7L)).thenReturn(java.util.Optional.of(team));
        when(matches.countByTeamAIdOrTeamBId(7L, 7L)).thenReturn(1L);

        var result = service.delete(7L);

        assertTrue(result.archived());
        assertTrue(team.isArchived());
        verify(teams, never()).delete(team);
    }

    @Test
    void deletesUnusedTeamPermanently() {
        Team team = new Team();
        team.setId(8L);
        when(teams.findById(8L)).thenReturn(java.util.Optional.of(team));

        var result = service.delete(8L);

        assertFalse(result.archived());
        verify(teams).delete(team);
    }
}
