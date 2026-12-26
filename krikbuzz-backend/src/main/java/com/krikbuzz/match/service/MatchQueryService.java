package com.krikbuzz.match.service;

import com.krikbuzz.ball.dto.BallResponse;
import com.krikbuzz.ball.dto.BattingScorecardRow;
import com.krikbuzz.ball.dto.BowlingScorecardRow;
import com.krikbuzz.ball.dto.OverSummary;
import com.krikbuzz.ball.entity.Ball;
import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.innings.dto.InningsResponse;
import com.krikbuzz.innings.dto.InningsScoreResponse;
import com.krikbuzz.innings.dto.InningsScorecardResponse;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.dto.MatchResponse;
import com.krikbuzz.match.dto.MatchBallReplayListResponse;
import com.krikbuzz.match.dto.MatchBallReplayResponse;
import com.krikbuzz.match.dto.MatchScorecardResponse;
import com.krikbuzz.match.dto.MatchSummaryResponse;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.player.entity.Player;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MatchQueryService {
    private final MatchService matchService;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;

    public MatchQueryService(MatchService matchService, InningsRepository inningsRepository,
                             BallRepository ballRepository) {
        this.matchService = matchService;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
    }

    @Transactional(readOnly = true)
    public List<InningsResponse> inningsForMatch(Long matchId) {
        matchService.requireMatch(matchId);
        return inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId)
                .stream().map(this::toInningsResponse).toList();
    }

    @Transactional(readOnly = true)
    public MatchBallReplayListResponse replayBalls(Long matchId, long since) {
        matchService.requireMatch(matchId);
        List<MatchBallReplayResponse> replay = ballRepository
                .findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(matchId, since)
                .stream()
                .map(ball -> new MatchBallReplayResponse(
                        ball.getSequenceNumber(),
                        ball.getInnings().getInningsNumber(),
                        ball.getOverNumber(),
                        ball.getBallNumber(),
                        ball.getStriker().getFullName(),
                        ball.getBowler().getFullName(),
                        ball.getTotalRuns(),
                        ball.getWicketType() == WicketType.NONE ? 0 : 1,
                        ball.getCommentary()))
                .toList();
        return new MatchBallReplayListResponse(replay);
    }

    @Transactional(readOnly = true)
    public List<BallResponse> balls(Long inningsId) {
        requireInnings(inningsId);
        return ballRepository.findByInningsIdOrderBySequenceNumberAsc(inningsId)
                .stream().map(this::toBallResponse).toList();
    }

    @Transactional(readOnly = true)
    public InningsScoreResponse score(Long inningsId) {
        Innings innings = requireInnings(inningsId);
        return toScore(innings);
    }

    @Transactional(readOnly = true)
    public List<BattingScorecardRow> batting(Long inningsId) {
        requireInnings(inningsId);
        List<Ball> balls = ballRepository.findByInningsIdOrderBySequenceNumberAsc(inningsId);
        Map<Long, BattingTotals> totals = new LinkedHashMap<>();
        for (Ball ball : balls) {
            Player batter = ball.getStriker();
            BattingTotals row = totals.computeIfAbsent(batter.getId(),
                    ignored -> new BattingTotals(batter));
            row.runs += ball.getBatsmanRuns();
            if (ball.getExtraType() != ExtraType.WIDE) {
                row.balls++;
            }
            if (ball.getBatsmanRuns() == 4) {
                row.fours++;
            }
            if (ball.getBatsmanRuns() == 6) {
                row.sixes++;
            }
            if (ball.getWicketPlayer() != null
                    && ball.getWicketPlayer().getId().equals(batter.getId())) {
                row.dismissal = ball.getWicketType().name().toLowerCase().replace('_', ' ');
            }
        }
        return totals.values().stream().map(row -> new BattingScorecardRow(
                row.player.getId(), row.player.getFullName(), row.runs, row.balls, row.fours,
                row.sixes, row.balls == 0 ? 0.0 : round(row.runs * 100.0 / row.balls),
                row.dismissal == null ? "not out" : row.dismissal)).toList();
    }

    @Transactional(readOnly = true)
    public List<BowlingScorecardRow> bowling(Long inningsId) {
        requireInnings(inningsId);
        List<Ball> balls = ballRepository.findByInningsIdOrderBySequenceNumberAsc(inningsId);
        Map<Long, BowlingTotals> totals = new LinkedHashMap<>();
        for (Ball ball : balls) {
            Player bowler = ball.getBowler();
            BowlingTotals row = totals.computeIfAbsent(bowler.getId(),
                    ignored -> new BowlingTotals(bowler));
            if (Boolean.TRUE.equals(ball.getLegalDelivery())) {
                row.legalBalls++;
            }
            if (ball.getExtraType() != ExtraType.BYE && ball.getExtraType() != ExtraType.LEG_BYE) {
                row.runs += ball.getTotalRuns();
                row.overRuns.merge(ball.getOverNumber(), ball.getTotalRuns(), Integer::sum);
            } else {
                row.overRuns.putIfAbsent(ball.getOverNumber(), 0);
            }
            if (ball.getWicketType() != WicketType.NONE && ball.getWicketType() != WicketType.RUN_OUT) {
                row.wickets++;
            }
            row.overLegalBalls.merge(ball.getOverNumber(),
                    Boolean.TRUE.equals(ball.getLegalDelivery()) ? 1 : 0, Integer::sum);
        }
        return totals.values().stream().map(row -> {
            int maidens = (int) row.overLegalBalls.entrySet().stream()
                    .filter(entry -> entry.getValue() == 6
                            && row.overRuns.getOrDefault(entry.getKey(), 0) == 0)
                    .count();
            return new BowlingScorecardRow(row.player.getId(), row.player.getFullName(),
                    row.legalBalls, row.runs, row.wickets,
                    row.legalBalls == 0 ? 0.0 : round(row.runs * 6.0 / row.legalBalls), maidens);
        }).toList();
    }

    @Transactional(readOnly = true)
    public MatchScorecardResponse scorecard(Long matchId) {
        Match match = matchService.requireMatch(matchId);
        List<InningsScorecardResponse> innings = inningsRepository
                .findByMatchIdOrderByInningsNumberAsc(matchId).stream()
                .map(item -> new InningsScorecardResponse(toScore(item), batting(item.getId()),
                        bowling(item.getId())))
                .toList();
        return new MatchScorecardResponse(toMatchResponse(match), innings);
    }

    @Transactional(readOnly = true)
    public MatchSummaryResponse summary(Long matchId) {
        Match match = matchService.requireMatch(matchId);
        List<InningsResponse> innings = inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId)
                .stream().map(this::toInningsResponse).toList();
        String result = match.getResultSummary();
        if (result == null) {
            result = switch (match.getStatus()) {
                case SCHEDULED -> "Match is scheduled";
                case LIVE -> "Match in progress";
                case COMPLETED -> "Match completed";
                case ABANDONED -> "Match abandoned";
            };
        }
        return new MatchSummaryResponse(toMatchResponse(match), innings, result);
    }

    @Transactional(readOnly = true)
    public List<OverSummary> overs(Long matchId) {
        matchService.requireMatch(matchId);
        List<OverSummary> result = new ArrayList<>();
        for (Innings innings : inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId)) {
            Map<Integer, List<Ball>> grouped = new LinkedHashMap<>();
            for (Ball ball : ballRepository.findByInningsIdOrderBySequenceNumberAsc(innings.getId())) {
                grouped.computeIfAbsent(ball.getOverNumber(), ignored -> new ArrayList<>()).add(ball);
            }
            grouped.forEach((overNumber, deliveries) -> {
                int runs = deliveries.stream().mapToInt(Ball::getTotalRuns).sum();
                int wickets = (int) deliveries.stream()
                        .filter(ball -> ball.getWicketType() != WicketType.NONE).count();
                int legal = (int) deliveries.stream()
                        .filter(ball -> Boolean.TRUE.equals(ball.getLegalDelivery())).count();
                result.add(new OverSummary(innings.getId(), overNumber, runs, wickets, legal,
                        deliveries.stream().map(this::toBallResponse).toList()));
            });
        }
        return result;
    }

    private Innings requireInnings(Long id) {
        return inningsRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Innings " + id + " was not found"));
    }

    private InningsScoreResponse toScore(Innings innings) {
        double overs = innings.getLegalBalls() / 6.0;
        String oversText = innings.getLegalBalls() / 6 + "." + innings.getLegalBalls() % 6;
        double runRate = overs == 0 ? 0.0 : round(innings.getTotalRuns() / overs);
        Integer target = innings.getInningsNumber() == 2
                ? inningsRepository.findByMatchIdAndInningsNumber(innings.getMatch().getId(), 1)
                .map(first -> first.getTotalRuns() + 1).orElse(null)
                : null;
        return new InningsScoreResponse(toInningsResponse(innings), oversText, runRate, target);
    }

    private InningsResponse toInningsResponse(Innings innings) {
        return new InningsResponse(innings.getId(), innings.getMatch().getId(), innings.getInningsNumber(),
                innings.getBattingTeam().getId(), innings.getBattingTeam().getTeamName(),
                innings.getBowlingTeam().getId(), innings.getBowlingTeam().getTeamName(),
                innings.getTotalRuns(), innings.getTotalWickets(), innings.getLegalBalls(),
                innings.getExtras(), innings.getStatus(), innings.getStartedAt(), innings.getCompletedAt());
    }

    private BallResponse toBallResponse(Ball ball) {
        return new BallResponse(ball.getId(), ball.getMatch().getId(), ball.getInnings().getId(),
                ball.getSequenceNumber(), ball.getOverNumber(), ball.getBallNumber(),
                playerSummary(ball.getStriker()), playerSummary(ball.getNonStriker()),
                playerSummary(ball.getBowler()), ball.getBatsmanRuns(), ball.getExtraRuns(),
                ball.getTotalRuns(), ball.getExtraType(), ball.getWicketType(),
                playerSummary(ball.getWicketPlayer()), ball.getLegalDelivery(), ball.getCommentary(),
                ball.getCreatedAt());
    }

    private BallResponse.PlayerSummary playerSummary(Player player) {
        return player == null ? null : new BallResponse.PlayerSummary(player.getId(), player.getFullName());
    }

    private MatchResponse toMatchResponse(Match match) {
        MatchResponse.TeamSummary teamA = summary(match.getTeamA());
        MatchResponse.TeamSummary teamB = summary(match.getTeamB());
        return new MatchResponse(match.getId(), match.getMatchName(), teamA, teamB,
                match.getVenue(), match.getMatchType(), match.getTotalOvers(),
                match.getTossWinner() == null ? null : summary(match.getTossWinner()),
                match.getTossDecision(),
                match.getWinnerTeam() == null ? null : summary(match.getWinnerTeam()),
                match.getResultSummary(), match.getStatus(), match.getScheduledAt(),
                match.getStartedAt(), match.getCompletedAt(), match.getCreatedAt());
    }

    private MatchResponse.TeamSummary summary(com.krikbuzz.team.entity.Team team) {
        return new MatchResponse.TeamSummary(team.getId(), team.getTeamName(), team.getShortName());
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static class BattingTotals {
        private final Player player;
        private int runs;
        private int balls;
        private int fours;
        private int sixes;
        private String dismissal;

        private BattingTotals(Player player) {
            this.player = player;
        }
    }

    private static class BowlingTotals {
        private final Player player;
        private int legalBalls;
        private int runs;
        private int wickets;
        private final Map<Integer, Integer> overRuns = new LinkedHashMap<>();
        private final Map<Integer, Integer> overLegalBalls = new LinkedHashMap<>();

        private BowlingTotals(Player player) {
            this.player = player;
        }
    }
}
