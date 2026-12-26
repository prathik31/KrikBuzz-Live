package com.krikbuzz.player.service;

import com.krikbuzz.common.exception.DuplicateResourceException;
import com.krikbuzz.common.exception.InvalidMatchStateException;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.common.dto.RemovalResponse;
import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.player.dto.PlayerRequest;
import com.krikbuzz.player.dto.PlayerResponse;
import com.krikbuzz.player.entity.Player;
import com.krikbuzz.player.repository.PlayerRepository;
import com.krikbuzz.team.entity.Team;
import com.krikbuzz.team.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PlayerService {
    private final PlayerRepository players;
    private final TeamRepository teams;
    private final BallRepository balls;

    public PlayerService(PlayerRepository players, TeamRepository teams, BallRepository balls) {
        this.players = players;
        this.teams = teams;
        this.balls = balls;
    }

    @Transactional
    public PlayerResponse create(PlayerRequest request) {
        Team team = requireTeam(request.teamId());
        ensureTeamActive(team);
        ensureJerseyAvailable(team.getId(), request.jerseyNumber(), null);
        Player player = new Player();
        apply(player, request, team);
        return toResponse(players.save(player));
    }

    @Transactional(readOnly = true)
    public List<PlayerResponse> list() {
        return players.findAllByOrderByIdAsc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PlayerResponse get(Long id) {
        return toResponse(requirePlayer(id));
    }

    @Transactional(readOnly = true)
    public List<PlayerResponse> byTeam(Long teamId) {
        requireTeam(teamId);
        return players.findByTeamIdOrderByIdAsc(teamId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public PlayerResponse update(Long id, PlayerRequest request) {
        Player player = requirePlayer(id);
        ensurePlayerActive(player);
        Team team = requireTeam(request.teamId());
        if (!player.getTeam().getId().equals(team.getId())) {
            ensureTeamActive(team);
        }
        if (!player.getTeam().getId().equals(team.getId())
                && balls.countByStrikerIdOrNonStrikerIdOrBowlerIdOrWicketPlayerId(id, id, id, id) > 0) {
            throw new InvalidMatchStateException("A player in ball history cannot be moved to another team");
        }
        ensureJerseyAvailable(team.getId(), request.jerseyNumber(), id);
        apply(player, request, team);
        return toResponse(player);
    }

    @Transactional
    public RemovalResponse delete(Long id) {
        Player player = requirePlayer(id);
        if (balls.countByStrikerIdOrNonStrikerIdOrBowlerIdOrWicketPlayerId(id, id, id, id) > 0) {
            player.setArchived(true);
            return new RemovalResponse(true);
        }
        players.delete(player);
        return new RemovalResponse(false);
    }

    @Transactional
    public void restore(Long id) {
        Player player = requirePlayer(id);
        ensureTeamActive(player.getTeam());
        player.setArchived(false);
    }

    private Team requireTeam(Long id) {
        return teams.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Team " + id + " was not found"));
    }

    private void ensureTeamActive(Team team) {
        if (team.isArchived()) {
            throw new InvalidMatchStateException("Players can only be assigned to an active team");
        }
    }

    private void ensurePlayerActive(Player player) {
        if (player.isArchived()) {
            throw new InvalidMatchStateException("Restore this player before editing the profile");
        }
    }

    private Player requirePlayer(Long id) {
        return players.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Player " + id + " was not found"));
    }

    private void ensureJerseyAvailable(Long teamId, Integer jersey, Long playerId) {
        if (jersey == null) {
            return;
        }
        boolean exists = playerId == null
                ? players.existsByTeamIdAndJerseyNumber(teamId, jersey)
                : players.existsByTeamIdAndJerseyNumberAndIdNot(teamId, jersey, playerId);
        if (exists) {
            throw new DuplicateResourceException("Jersey number is already assigned in this team");
        }
    }

    private void apply(Player player, PlayerRequest request, Team team) {
        player.setFullName(request.fullName().trim());
        player.setCountry(request.country().trim());
        player.setRole(request.role());
        player.setBattingStyle(request.battingStyle());
        player.setBowlingStyle(request.bowlingStyle());
        player.setJerseyNumber(request.jerseyNumber());
        player.setTeam(team);
    }

    private PlayerResponse toResponse(Player player) {
        return new PlayerResponse(player.getId(), player.getFullName(), player.getCountry(),
                player.getRole(), player.getBattingStyle(), player.getBowlingStyle(),
                player.getJerseyNumber(), player.getTeam().getId(), player.getTeam().getTeamName(),
                player.getCreatedAt(), player.isArchived());
    }
}
