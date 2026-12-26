package com.krikbuzz.scoring.service;

import com.krikbuzz.ball.dto.BallEvent;
import com.krikbuzz.ball.dto.BallResponse;
import com.krikbuzz.ball.dto.DeliveryRequest;
import com.krikbuzz.ball.entity.Ball;
import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.common.exception.InvalidDeliveryException;
import com.krikbuzz.common.exception.InvalidMatchStateException;
import com.krikbuzz.common.exception.InvalidPlayerSelectionException;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.dto.MatchDeliveryEvent;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.repository.MatchRepository;
import com.krikbuzz.match.service.MatchService;
import com.krikbuzz.player.entity.Player;
import com.krikbuzz.player.repository.PlayerRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class ScoringService {
    private final InningsRepository inningsRepository;
    private final MatchRepository matchRepository;
    private final PlayerRepository playerRepository;
    private final BallRepository ballRepository;
    private final ApplicationEventPublisher eventPublisher;

    public ScoringService(InningsRepository inningsRepository, MatchRepository matchRepository,
                          PlayerRepository playerRepository, BallRepository ballRepository,
                          ApplicationEventPublisher eventPublisher) {
        this.inningsRepository = inningsRepository;
        this.matchRepository = matchRepository;
        this.playerRepository = playerRepository;
        this.ballRepository = ballRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public BallEvent recordDelivery(Long inningsId, DeliveryRequest request) {
        Long matchId = inningsRepository.findMatchIdByInningsId(inningsId)
                .orElseThrow(() -> new ResourceNotFoundException("Innings " + inningsId + " was not found"));
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match was not found"));
        Innings innings = inningsRepository.findByIdForUpdate(inningsId)
                .orElseThrow(() -> new ResourceNotFoundException("Innings " + inningsId + " was not found"));

        if (match.getStatus() != MatchStatus.LIVE || innings.getStatus() != InningsStatus.IN_PROGRESS) {
            throw new InvalidMatchStateException("Deliveries can only be recorded in a live innings");
        }

        validateRuns(request);
        Player striker = requirePlayer(request.strikerId());
        Player nonStriker = requirePlayer(request.nonStrikerId());
        Player bowler = requirePlayer(request.bowlerId());
        validatePlayers(innings, striker, nonStriker, bowler);

        if (innings.getCurrentStriker() != null
                && (innings.getCurrentNonStriker() == null
                || !innings.getCurrentStriker().getId().equals(striker.getId())
                || !innings.getCurrentNonStriker().getId().equals(nonStriker.getId()))) {
            throw new InvalidPlayerSelectionException("Selected batters do not match the current crease");
        }

        Player wicketPlayer = request.wicketPlayerId() == null
                ? null : requirePlayer(request.wicketPlayerId());
        validateWicket(request, striker, nonStriker, wicketPlayer);

        List<Player> squad = playerRepository.findByTeamIdOrderByIdAsc(innings.getBattingTeam().getId());
        if (squad.size() < 2) {
            throw new InvalidPlayerSelectionException("The batting team needs at least two players");
        }

        int oldLegalBalls = innings.getLegalBalls();
        int legalIncrement = request.extraType() == ExtraType.WIDE
                || request.extraType() == ExtraType.NO_BALL ? 0 : 1;
        int newLegalBalls = oldLegalBalls + legalIncrement;
        if (match.getMatchType() != MatchType.TEST
                && newLegalBalls > match.getTotalOvers() * 6) {
            throw new InvalidDeliveryException("The allocated overs have already been completed");
        }

        int totalRuns = totalRuns(request);
        int runningRuns = completedRuns(request);
        boolean legal = legalIncrement == 1;
        int overNumber = oldLegalBalls / 6 + 1;
        int ballNumber = oldLegalBalls % 6 + 1;
        Ball previousBall = ballRepository.findFirstByInningsIdOrderBySequenceNumberDesc(inningsId)
                .orElse(null);
        if (previousBall != null && previousBall.getOverNumber() == overNumber
                && !previousBall.getBowler().getId().equals(bowler.getId())) {
            throw new InvalidPlayerSelectionException("The same bowler must complete the current over");
        }
        long sequenceNumber = ballRepository.findFirstByMatchIdOrderBySequenceNumberDesc(match.getId())
                .map(last -> last.getSequenceNumber() + 1)
                .orElse(1L);

        Ball ball = new Ball();
        ball.setMatch(match);
        ball.setInnings(innings);
        ball.setSequenceNumber(sequenceNumber);
        ball.setOverNumber(overNumber);
        ball.setBallNumber(ballNumber);
        ball.setStriker(striker);
        ball.setNonStriker(nonStriker);
        ball.setBowler(bowler);
        ball.setBatsmanRuns(request.batsmanRuns());
        ball.setExtraRuns(request.extraRuns());
        ball.setTotalRuns(totalRuns);
        ball.setExtraType(request.extraType());
        ball.setWicketType(request.wicketType());
        ball.setWicketPlayer(wicketPlayer);
        ball.setLegalDelivery(legal);
        ball.setCommentary(request.commentary());

        innings.setTotalRuns(innings.getTotalRuns() + totalRuns);
        innings.setExtras(innings.getExtras() + totalRuns - request.batsmanRuns());
        innings.setLegalBalls(newLegalBalls);
        if (request.wicketType() != WicketType.NONE) {
            innings.setTotalWickets(innings.getTotalWickets() + 1);
        }

        Player nextStriker = striker;
        Player nextNonStriker = nonStriker;
        if (runningRuns % 2 == 1) {
            Player swap = nextStriker;
            nextStriker = nextNonStriker;
            nextNonStriker = swap;
        }
        if (legal && newLegalBalls % 6 == 0) {
            Player swap = nextStriker;
            nextStriker = nextNonStriker;
            nextNonStriker = swap;
        }

        if (wicketPlayer != null) {
            if (nextStriker.getId().equals(wicketPlayer.getId())) {
                nextStriker = incomingBatter(squad, inningsId, wicketPlayer, striker, nonStriker);
            } else if (nextNonStriker.getId().equals(wicketPlayer.getId())) {
                nextNonStriker = incomingBatter(squad, inningsId, wicketPlayer, striker, nonStriker);
            }
        }
        ballRepository.save(ball);
        innings.setCurrentStriker(nextStriker);
        innings.setCurrentNonStriker(nextNonStriker);

        int maxWickets = Math.min(10, squad.size() - 1);
        boolean allOut = innings.getTotalWickets() >= maxWickets;
        boolean oversComplete = match.getMatchType() != MatchType.TEST
                && newLegalBalls >= match.getTotalOvers() * 6;
        boolean targetReached = match.getMatchType() != MatchType.TEST
                && innings.getInningsNumber() == 2
                && inningsRepository.findByMatchIdAndInningsNumber(match.getId(), 1)
                .map(first -> innings.getTotalRuns() > first.getTotalRuns())
                .orElse(false);

        if (targetReached || allOut || oversComplete) {
            completeInnings(match, innings);
            nextStriker = innings.getCurrentStriker();
            nextNonStriker = innings.getCurrentNonStriker();
        }

        BallEvent event = new BallEvent(match.getId(), innings.getId(), sequenceNumber, overNumber, ballNumber,
                totalRuns, innings.getTotalWickets(), innings.getTotalRuns(), innings.getStatus(),
                nextStriker == null ? null : nextStriker.getId(),
                nextNonStriker == null ? null : nextNonStriker.getId());
        BallResponse delivery = new BallResponse(ball.getId(), match.getId(), innings.getId(),
                sequenceNumber, overNumber, ballNumber,
                playerSummary(striker), playerSummary(nonStriker), playerSummary(bowler),
                request.batsmanRuns(), request.extraRuns(), totalRuns, request.extraType(),
                request.wicketType(), playerSummary(wicketPlayer), legal, request.commentary(),
                ball.getCreatedAt());
        eventPublisher.publishEvent(new MatchDeliveryEvent(match.getId(), innings.getId(),
                sequenceNumber, overNumber, ballNumber, innings.getInningsNumber(),
                innings.getBattingTeam().getTeamName(), playerSummary(striker),
                playerSummary(nonStriker), playerSummary(bowler), totalRuns,
                innings.getTotalWickets(), innings.getTotalRuns(), innings.getLegalBalls(),
                innings.getExtras(), innings.getStatus(),
                nextStriker == null ? null : nextStriker.getId(),
                nextNonStriker == null ? null : nextNonStriker.getId(),
                playerSummary(nextStriker), playerSummary(nextNonStriker), delivery));
        return event;
    }

    private BallResponse.PlayerSummary playerSummary(Player player) {
        return player == null ? null : new BallResponse.PlayerSummary(player.getId(), player.getFullName());
    }

    private void completeInnings(Match match, Innings innings) {
        innings.setStatus(InningsStatus.COMPLETED);
        innings.setCompletedAt(LocalDateTime.now());
        int completedNumber = innings.getInningsNumber();
        if (match.getMatchType() == MatchType.TEST) {
            if (completedNumber < 4) {
                TeamPair next = nextTeams(match, completedNumber);
                inningsRepository.save(MatchService.newInnings(match, completedNumber + 1,
                        next.batting(), next.bowling()));
            } else {
                finishMatch(match, "Test innings complete");
            }
            return;
        }
        if (completedNumber == 1) {
            inningsRepository.save(MatchService.newInnings(match, 2,
                    innings.getBowlingTeam(), innings.getBattingTeam()));
            return;
        }

        Innings first = inningsRepository.findByMatchIdAndInningsNumber(match.getId(), 1)
                .orElseThrow(() -> new InvalidMatchStateException("First innings was not found"));
        int firstRuns = first.getTotalRuns();
        int chaseRuns = innings.getTotalRuns();
        if (chaseRuns > firstRuns) {
            int maximumWickets = (int) Math.min(10L,
                    Math.max(1L, playerRepository.countByTeamId(innings.getBattingTeam().getId()) - 1));
            int wicketsRemaining = Math.max(0, maximumWickets - innings.getTotalWickets());
            match.setWinnerTeam(innings.getBattingTeam());
            match.setResultSummary(innings.getBattingTeam().getTeamName()
                    + " won by " + wicketsRemaining + " wickets");
        } else if (chaseRuns < firstRuns) {
            match.setWinnerTeam(first.getBattingTeam());
            match.setResultSummary(first.getBattingTeam().getTeamName()
                    + " won by " + (firstRuns - chaseRuns) + " runs");
        } else {
            match.setResultSummary("Match tied");
        }
        finishMatch(match, match.getResultSummary());
    }

    private TeamPair nextTeams(Match match, int completedNumber) {
        Innings first = inningsRepository.findByMatchIdAndInningsNumber(match.getId(), 1)
                .orElseThrow(() -> new InvalidMatchStateException("First innings was not found"));
        boolean firstTeamBatsNext = completedNumber % 2 == 0;
        return firstTeamBatsNext
                ? new TeamPair(first.getBattingTeam(), first.getBowlingTeam())
                : new TeamPair(first.getBowlingTeam(), first.getBattingTeam());
    }

    private void finishMatch(Match match, String result) {
        match.setStatus(MatchStatus.COMPLETED);
        match.setCompletedAt(LocalDateTime.now());
        match.setResultSummary(result);
    }

    private Player incomingBatter(List<Player> squad, Long inningsId, Player dismissed,
                                 Player striker, Player nonStriker) {
        Set<Long> unavailable = new HashSet<>();
        unavailable.add(dismissed.getId());
        unavailable.add(striker.getId());
        unavailable.add(nonStriker.getId());
        ballRepository.findByInningsIdOrderBySequenceNumberAsc(inningsId).stream()
                .map(Ball::getWicketPlayer)
                .filter(player -> player != null)
                .map(Player::getId)
                .forEach(unavailable::add);
        return squad.stream()
                .filter(player -> !unavailable.contains(player.getId()))
                .findFirst()
                .orElse(null);
    }

    private void validatePlayers(Innings innings, Player striker, Player nonStriker, Player bowler) {
        if (striker.getId().equals(nonStriker.getId())) {
            throw new InvalidPlayerSelectionException("Striker and non-striker must be different players");
        }
        if (!striker.getTeam().getId().equals(innings.getBattingTeam().getId())
                || !nonStriker.getTeam().getId().equals(innings.getBattingTeam().getId())
                || !bowler.getTeam().getId().equals(innings.getBowlingTeam().getId())) {
            throw new InvalidPlayerSelectionException("Players must belong to the correct batting and bowling teams");
        }
    }

    private void validateRuns(DeliveryRequest request) {
        if (request.batsmanRuns() < 0 || request.extraRuns() < 0 || request.batsmanRuns() > 6) {
            throw new InvalidDeliveryException("Runs must be non-negative and batsman runs cannot exceed six");
        }
        if (request.extraType() == ExtraType.NONE && request.extraRuns() != 0) {
            throw new InvalidDeliveryException("A normal delivery cannot have extra runs");
        }
        if ((request.extraType() == ExtraType.WIDE || request.extraType() == ExtraType.BYE
                || request.extraType() == ExtraType.LEG_BYE) && request.batsmanRuns() != 0) {
            throw new InvalidDeliveryException("This extra type cannot include batsman runs");
        }
    }

    private void validateWicket(DeliveryRequest request, Player striker, Player nonStriker, Player wicketPlayer) {
        WicketType type = request.wicketType();
        if (type == WicketType.NONE) {
            if (wicketPlayer != null) {
                throw new InvalidDeliveryException("A wicket player cannot be set when wicket type is NONE");
            }
            return;
        }
        if (wicketPlayer == null || (!wicketPlayer.getId().equals(striker.getId())
                && !wicketPlayer.getId().equals(nonStriker.getId()))) {
            throw new InvalidDeliveryException("The dismissed player must be one of the batters at the crease");
        }
        if (type != WicketType.RUN_OUT && !wicketPlayer.getId().equals(striker.getId())) {
            throw new InvalidDeliveryException("Only a run out can dismiss the non-striker");
        }
        if (request.extraType() == ExtraType.WIDE
                && type != WicketType.RUN_OUT && type != WicketType.STUMPED) {
            throw new InvalidDeliveryException("A wide can only result in a run out or stumping");
        }
        if (request.extraType() == ExtraType.NO_BALL && type != WicketType.RUN_OUT) {
            throw new InvalidDeliveryException("A no-ball can only result in a run out");
        }
    }

    private int totalRuns(DeliveryRequest request) {
        return switch (request.extraType()) {
            case NONE, BYE, LEG_BYE -> request.batsmanRuns() + request.extraRuns();
            case WIDE -> 1 + request.extraRuns();
            case NO_BALL -> 1 + request.batsmanRuns() + request.extraRuns();
        };
    }

    private int completedRuns(DeliveryRequest request) {
        return switch (request.extraType()) {
            case NONE -> request.batsmanRuns();
            case WIDE, BYE, LEG_BYE -> request.extraRuns();
            case NO_BALL -> request.batsmanRuns() + request.extraRuns();
        };
    }

    private Player requirePlayer(Long id) {
        return playerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Player " + id + " was not found"));
    }

    private record TeamPair(com.krikbuzz.team.entity.Team batting,
                            com.krikbuzz.team.entity.Team bowling) {
    }
}
