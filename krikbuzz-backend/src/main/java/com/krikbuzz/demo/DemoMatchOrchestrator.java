package com.krikbuzz.demo;

import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.enums.PlayerRole;
import com.krikbuzz.common.enums.TossDecision;
import com.krikbuzz.match.dto.MatchRequest;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.service.MatchService;
import com.krikbuzz.match.service.MatchSimulatorService;
import com.krikbuzz.player.dto.PlayerRequest;
import com.krikbuzz.player.repository.PlayerRepository;
import com.krikbuzz.player.service.PlayerService;
import com.krikbuzz.team.dto.TeamRequest;
import com.krikbuzz.team.entity.Team;
import com.krikbuzz.team.repository.TeamRepository;
import com.krikbuzz.team.service.TeamService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "krikbuzz.demo.enabled", havingValue = "true", matchIfMissing = true)
public class DemoMatchOrchestrator {
    private static final Logger logger = LoggerFactory.getLogger(DemoMatchOrchestrator.class);
    private final String owner = UUID.randomUUID().toString();
    private final DemoMatchLock lock;
    private final DemoMatchAliasService aliasService;
    private final TeamRepository teams;
    private final PlayerRepository players;
    private final TeamService teamService;
    private final PlayerService playerService;
    private final MatchService matchService;
    private final MatchSimulatorService simulator;
    private Long activeMatchId;
    private boolean ownsLock;

    public DemoMatchOrchestrator(DemoMatchLock lock, DemoMatchAliasService aliasService,
                                 TeamRepository teams, PlayerRepository players,
                                 TeamService teamService, PlayerService playerService,
                                 MatchService matchService, MatchSimulatorService simulator) {
        this.lock = lock;
        this.aliasService = aliasService;
        this.teams = teams;
        this.players = players;
        this.teamService = teamService;
        this.playerService = playerService;
        this.matchService = matchService;
        this.simulator = simulator;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        maintain();
    }

    @Scheduled(fixedDelayString = "${krikbuzz.demo.heartbeat-ms:5000}")
    public synchronized void maintain() {
        try {
            ownsLock = lock.acquireOrRenew(owner);
            if (!ownsLock) {
                stopLocalSimulation();
                return;
            }
            Match match = resolveOrCreateDemo();
            activeMatchId = match.getId();
            if (match.getStatus() == MatchStatus.COMPLETED
                    || match.getStatus() == MatchStatus.ABANDONED) {
                match = createDemoMatch();
                aliasService.bind(match);
                activeMatchId = match.getId();
            }
            if (match.getStatus() == MatchStatus.SCHEDULED) matchService.start(match.getId());
            if (!simulator.status(match.getId()).running()) simulator.start(match.getId(), 3);
        } catch (RedisConnectionFailureException exception) {
            logger.error("Demo simulator coordination is unavailable; refusing to run without the distributed lock");
            stopLocalSimulation();
        } catch (RuntimeException exception) {
            logger.error("Unable to initialize or maintain the public demo match", exception);
        }
    }

    public Match resolveOrCreateDemo() {
        return aliasService.resolve()
                .orElseGet(() -> {
                    Match created = createDemoMatch();
                    aliasService.bind(created);
                    return created;
                });
    }

    private Match createDemoMatch() {
        List<Team> selected = findUsableTeams();
        Team teamA = selected.get(0);
        Team teamB = selected.get(1);
        seedSquadIfNeeded(teamA);
        seedSquadIfNeeded(teamB);
        var created = matchService.create(new MatchRequest("Krikbuzz Live Demo", teamA.getId(), teamB.getId(),
                "Krikbuzz Demo Ground", MatchType.T20, 20, teamA.getId(), TossDecision.BAT,
                LocalDateTime.now()));
        return matchService.requireMatch(created.id());
    }

    private List<Team> findUsableTeams() {
        List<Team> usable = teams.findAll().stream()
                .filter(team -> players.countByTeamId(team.getId()) >= 3)
                .limit(2)
                .toList();
        if (usable.size() == 2) return usable;
        Team first = ensureTeam("Krikbuzz Demo Hawks", "KDH");
        Team second = ensureTeam("Krikbuzz Demo Strikers", "KDS");
        return List.of(first, second);
    }

    private Team ensureTeam(String name, String shortName) {
        return teams.findAll().stream().filter(team -> team.getTeamName().equalsIgnoreCase(name))
                .findFirst().orElseGet(() -> {
                    String suffix = UUID.randomUUID().toString().substring(0, 4).toUpperCase();
                    var created = teamService.create(new TeamRequest(name + " " + suffix, shortName + suffix,
                            "International", null));
                    return teams.findById(created.id()).orElseThrow();
                });
    }

    private void seedSquadIfNeeded(Team team) {
        List<com.krikbuzz.player.entity.Player> squad = players.findByTeamIdOrderByIdAsc(team.getId());
        int nextJersey = squad.stream().map(com.krikbuzz.player.entity.Player::getJerseyNumber)
                .filter(java.util.Objects::nonNull).mapToInt(Integer::intValue).max().orElse(0) + 1;
        while (squad.size() < 3) {
            int position = squad.size() + 1;
            PlayerRole role = position == 3 ? PlayerRole.BOWLER : PlayerRole.BATSMAN;
            playerService.create(new PlayerRequest("Demo " + team.getShortName() + " Player " + position,
                    "International", role, "Right-hand", position == 3 ? "Right-arm" : null,
                    nextJersey++, team.getId()));
            squad = players.findByTeamIdOrderByIdAsc(team.getId());
        }
    }

    @PreDestroy
    public synchronized void shutdown() {
        stopLocalSimulation();
        if (ownsLock) {
            try {
                lock.release(owner);
            } catch (RedisConnectionFailureException exception) {
                logger.warn("Unable to release the demo lock during shutdown");
            }
        }
    }

    private void stopLocalSimulation() {
        if (activeMatchId != null) {
            try {
                if (simulator.status(activeMatchId).running()) simulator.stop(activeMatchId);
            } catch (RuntimeException ignored) {
                logger.warn("Unable to stop local demo simulation after losing the Redis lease");
            }
        }
    }
}
