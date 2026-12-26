package com.krikbuzz.match.service;

import com.krikbuzz.ball.dto.BallEvent;
import com.krikbuzz.ball.dto.DeliveryRequest;
import com.krikbuzz.ball.entity.Ball;
import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.common.exception.InvalidMatchStateException;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.dto.SimulationStatusResponse;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.player.entity.Player;
import com.krikbuzz.player.repository.PlayerRepository;
import com.krikbuzz.scoring.service.ScoringService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Service
public class MatchSimulatorService {
    private static final Logger logger = LoggerFactory.getLogger(MatchSimulatorService.class);

    private final MatchService matchService;
    private final InningsRepository inningsRepository;
    private final PlayerRepository playerRepository;
    private final BallRepository ballRepository;
    private final ScoringService scoringService;
    private final ScheduledExecutorService executor = Executors.newScheduledThreadPool(2);
    private final Map<Long, SimulationTask> tasks = new ConcurrentHashMap<>();

    public MatchSimulatorService(MatchService matchService, InningsRepository inningsRepository,
                                 PlayerRepository playerRepository, BallRepository ballRepository,
                                 ScoringService scoringService) {
        this.matchService = matchService;
        this.inningsRepository = inningsRepository;
        this.playerRepository = playerRepository;
        this.ballRepository = ballRepository;
        this.scoringService = scoringService;
    }

    public synchronized SimulationStatusResponse start(Long matchId, int intervalSeconds) {
        Match match = matchService.requireMatch(matchId);
        if (match.getStatus() != MatchStatus.LIVE) {
            throw new InvalidMatchStateException("Simulation can only start for a live match");
        }
        if (match.getMatchType() == MatchType.TEST) {
            throw new InvalidMatchStateException("Simulation currently supports T20 and ODI matches only");
        }
        if (intervalSeconds < 1 || intervalSeconds > 3600) {
            throw new InvalidMatchStateException("Simulation interval must be between 1 and 3600 seconds");
        }
        if (tasks.containsKey(matchId)) {
            throw new InvalidMatchStateException("A simulation is already running for this match");
        }
        Innings activeInnings = inningsRepository
                .findFirstByMatchIdAndStatusOrderByInningsNumberDesc(matchId, InningsStatus.IN_PROGRESS)
                .orElseThrow(() -> new InvalidMatchStateException("The live match has no active innings"));
        if (playerRepository.findByTeamIdOrderByIdAsc(activeInnings.getBattingTeam().getId()).size() < 2
                || playerRepository.findByTeamIdOrderByIdAsc(activeInnings.getBowlingTeam().getId()).isEmpty()) {
            throw new InvalidMatchStateException("Simulation requires at least two batters and one bowler");
        }

        SimulationTask task = new SimulationTask(intervalSeconds);
        ScheduledFuture<?> future = executor.scheduleWithFixedDelay(
                () -> generateDelivery(matchId), intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
        task.future = future;
        tasks.put(matchId, task);
        return new SimulationStatusResponse(matchId, true, intervalSeconds);
    }

    public synchronized SimulationStatusResponse stop(Long matchId) {
        matchService.requireMatch(matchId);
        SimulationTask task = tasks.remove(matchId);
        if (task != null) {
            task.future.cancel(false);
        }
        return new SimulationStatusResponse(matchId, false, null);
    }

    public SimulationStatusResponse status(Long matchId) {
        matchService.requireMatch(matchId);
        SimulationTask task = tasks.get(matchId);
        return task == null
                ? new SimulationStatusResponse(matchId, false, null)
                : new SimulationStatusResponse(matchId, true, task.intervalSeconds);
    }

    @PreDestroy
    public synchronized void shutdown() {
        tasks.values().forEach(task -> task.future.cancel(false));
        tasks.clear();
        executor.shutdown();
    }

    private void generateDelivery(Long matchId) {
        try {
            Match match = matchService.requireMatch(matchId);
            if (match.getStatus() != MatchStatus.LIVE) {
                stop(matchId);
                return;
            }
            Innings innings = inningsRepository
                    .findFirstByMatchIdAndStatusOrderByInningsNumberDesc(matchId, InningsStatus.IN_PROGRESS)
                    .orElse(null);
            if (innings == null) {
                stop(matchId);
                return;
            }

            List<Player> batters = playerRepository.findByTeamIdOrderByIdAsc(innings.getBattingTeam().getId());
            List<Player> bowlers = playerRepository.findByTeamIdOrderByIdAsc(innings.getBowlingTeam().getId());
            if (batters.size() < 2 || bowlers.isEmpty()) {
                throw new InvalidMatchStateException("Simulation requires at least two batters and one bowler");
            }

            Player striker = innings.getCurrentStriker();
            Player nonStriker = innings.getCurrentNonStriker();
            if (striker == null || nonStriker == null) {
                striker = batters.get(0);
                nonStriker = batters.get(1);
            }
            int overIndex = innings.getLegalBalls() / 6;
            Player bowler = bowlers.get(overIndex % bowlers.size());
            Ball lastBall = ballRepository.findFirstByInningsIdOrderBySequenceNumberDesc(innings.getId())
                    .orElse(null);
            if (lastBall != null && lastBall.getOverNumber() == overIndex + 1) {
                bowler = lastBall.getBowler();
            }

            DeliveryRequest request = randomDelivery(striker, nonStriker, bowler);
            BallEvent event = scoringService.recordDelivery(innings.getId(), request);
            if (event.inningsStatus() == InningsStatus.COMPLETED
                    && matchService.get(matchId).status() == MatchStatus.COMPLETED) {
                stop(matchId);
            }
        } catch (RuntimeException exception) {
            logger.error("Match simulation stopped for match {} after an error", matchId, exception);
            stop(matchId);
        }
    }

    private DeliveryRequest randomDelivery(Player striker, Player nonStriker, Player bowler) {
        int roll = ThreadLocalRandom.current().nextInt(100);
        int batsmanRuns = 0;
        int extraRuns = 0;
        ExtraType extraType = ExtraType.NONE;
        WicketType wicketType = WicketType.NONE;
        Player dismissed = null;
        String commentary;

        if (roll < 24) {
            commentary = "Defended safely, no run.";
        } else if (roll < 53) {
            batsmanRuns = 1;
            commentary = "Worked away for a single.";
        } else if (roll < 62) {
            batsmanRuns = 2;
            commentary = "Good running, two runs.";
        } else if (roll < 65) {
            batsmanRuns = 3;
            commentary = "They come back for three.";
        } else if (roll < 80) {
            batsmanRuns = 4;
            commentary = "Driven to the boundary for four.";
        } else if (roll < 85) {
            batsmanRuns = 6;
            commentary = "Launched over the rope for six.";
        } else if (roll < 89) {
            extraType = ExtraType.WIDE;
            extraRuns = ThreadLocalRandom.current().nextInt(2);
            if (roll == 88) {
                wicketType = WicketType.STUMPED;
                dismissed = striker;
                commentary = "Stumped off a wide.";
            } else {
                commentary = "Wide down the leg side.";
            }
        } else if (roll < 92) {
            extraType = ExtraType.NO_BALL;
            batsmanRuns = ThreadLocalRandom.current().nextInt(3);
            if (roll == 91) {
                wicketType = WicketType.RUN_OUT;
                dismissed = striker;
                commentary = "Run out while attempting a run off a no-ball.";
            } else {
                commentary = "No-ball called by the umpire.";
            }
        } else if (roll < 95) {
            extraType = ExtraType.BYE;
            extraRuns = 1;
            commentary = "They steal a bye.";
        } else if (roll < 97) {
            extraType = ExtraType.LEG_BYE;
            extraRuns = 1;
            commentary = "A leg-bye taken.";
        } else {
            wicketType = switch (ThreadLocalRandom.current().nextInt(6)) {
                case 0 -> WicketType.BOWLED;
                case 1 -> WicketType.CAUGHT;
                case 2 -> WicketType.LBW;
                case 3 -> WicketType.RUN_OUT;
                case 4 -> WicketType.STUMPED;
                default -> WicketType.HIT_WICKET;
            };
            dismissed = striker;
            commentary = "Wicket! " + striker.getFullName() + " is dismissed.";
        }

        return new DeliveryRequest(striker.getId(), nonStriker.getId(), bowler.getId(),
                batsmanRuns, extraRuns, extraType, wicketType,
                dismissed == null ? null : dismissed.getId(), commentary);
    }

    private static class SimulationTask {
        private final int intervalSeconds;
        private ScheduledFuture<?> future;

        private SimulationTask(int intervalSeconds) {
            this.intervalSeconds = intervalSeconds;
        }
    }
}
