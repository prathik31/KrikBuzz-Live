package com.krikbuzz.team.service;

import com.krikbuzz.common.exception.DuplicateResourceException;
import com.krikbuzz.common.exception.InvalidMatchStateException;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.common.dto.RemovalResponse;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.repository.MatchRepository;
import com.krikbuzz.player.repository.PlayerRepository;
import com.krikbuzz.team.dto.TeamRequest;
import com.krikbuzz.team.dto.TeamResponse;
import com.krikbuzz.team.entity.Team;
import com.krikbuzz.team.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TeamService {
    private final TeamRepository teams;
    private final MatchRepository matches;
    private final InningsRepository innings;
    private final PlayerRepository players;

    public TeamService(TeamRepository teams, MatchRepository matches, InningsRepository innings,
                       PlayerRepository players) {
        this.teams = teams;
        this.matches = matches;
        this.innings = innings;
        this.players = players;
    }

    @Transactional
    public TeamResponse create(TeamRequest request) {
        String name = request.teamName().trim();
        String shortName = request.shortName().trim();
        if (teams.existsByTeamNameIgnoreCaseOrShortNameIgnoreCase(name, shortName)) {
            throw new DuplicateResourceException("Team name or short name is already in use");
        }
        Team team = new Team();
        apply(team, request);
        return toResponse(teams.save(team));
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> list() {
        return teams.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TeamResponse get(Long id) {
        return toResponse(requireTeam(id));
    }

    @Transactional
    public TeamResponse update(Long id, TeamRequest request) {
        Team team = requireTeam(id);
        if (team.isArchived()) {
            throw new InvalidMatchStateException("Restore this team before editing its profile");
        }
        String name = request.teamName().trim();
        String shortName = request.shortName().trim();
        if (teams.existsByTeamNameIgnoreCaseAndIdNot(name, id)
                || teams.existsByShortNameIgnoreCaseAndIdNot(shortName, id)) {
            throw new DuplicateResourceException("Team name or short name is already in use");
        }
        apply(team, request);
        return toResponse(team);
    }

    @Transactional
    public RemovalResponse delete(Long id) {
        Team team = requireTeam(id);
        if (matches.countByTeamAIdOrTeamBId(id, id) > 0
                || innings.countByBattingTeamIdOrBowlingTeamId(id, id) > 0
                || players.countByTeamId(id) > 0) {
            team.setArchived(true);
            return new RemovalResponse(true);
        }
        teams.delete(team);
        return new RemovalResponse(false);
    }

    @Transactional
    public void restore(Long id) {
        Team team = requireTeam(id);
        team.setArchived(false);
    }

    private Team requireTeam(Long id) {
        return teams.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Team " + id + " was not found"));
    }

    private void apply(Team team, TeamRequest request) {
        team.setTeamName(request.teamName().trim());
        team.setShortName(request.shortName().trim().toUpperCase());
        team.setCountry(request.country().trim());
        team.setLogoUrl(request.logoUrl() == null || request.logoUrl().isBlank()
                ? null : request.logoUrl().trim());
    }

    private TeamResponse toResponse(Team team) {
        return new TeamResponse(team.getId(), team.getTeamName(), team.getShortName(),
                team.getCountry(), team.getLogoUrl(), team.getCreatedAt(), team.isArchived());
    }
}
