package com.krikbuzz.match.service;

import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.enums.TossDecision;
import com.krikbuzz.common.exception.InvalidMatchStateException;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.dto.MatchRequest;
import com.krikbuzz.match.dto.MatchResponse;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.repository.MatchRepository;
import com.krikbuzz.team.entity.Team;
import com.krikbuzz.team.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class MatchService {
    private final MatchRepository matches;
    private final TeamRepository teams;
    private final InningsRepository innings;
    private final BallRepository balls;

    public MatchService(MatchRepository matches, TeamRepository teams,
                        InningsRepository innings, BallRepository balls) {
        this.matches = matches;
        this.teams = teams;
        this.innings = innings;
        this.balls = balls;
    }

    @Transactional
    public MatchResponse create(MatchRequest request) {
        Match match = new Match();
        apply(match, request);
        match.setStatus(MatchStatus.SCHEDULED);
        return toResponse(matches.save(match));
    }

    @Transactional(readOnly = true)
    public List<MatchResponse> list(MatchStatus status) {
        List<Match> result = status == null
                ? matches.findAllByOrderByScheduledAtAsc()
                : matches.findByStatusOrderByScheduledAtAsc(status);
        return result.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public MatchResponse get(Long id) {
        return toResponse(requireMatch(id));
    }

    @Transactional
    public MatchResponse update(Long id, MatchRequest request) {
        Match match = matches.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Match " + id + " was not found"));
        if (match.getStatus() != MatchStatus.SCHEDULED) {
            throw new InvalidMatchStateException("Only scheduled matches can be updated");
        }
        apply(match, request);
        return toResponse(match);
    }

    @Transactional
    public MatchResponse start(Long id) {
        Match match = matches.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Match " + id + " was not found"));
        if (match.getStatus() != MatchStatus.SCHEDULED) {
            throw new InvalidMatchStateException("Only scheduled matches can be started");
        }
        if (match.getTossWinner() == null || match.getTossDecision() == null) {
            throw new InvalidMatchStateException("Toss winner and decision are required before the match starts");
        }

        Team batting = match.getTossDecision() == TossDecision.BAT
                ? match.getTossWinner()
                : opposingTeam(match, match.getTossWinner().getId());
        Team bowling = opposingTeam(match, batting.getId());

        match.setStatus(MatchStatus.LIVE);
        match.setStartedAt(LocalDateTime.now());
        innings.save(newInnings(match, 1, batting, bowling));
        return toResponse(match);
    }

    @Transactional
    public MatchResponse abandon(Long id) {
        Match match = matches.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Match " + id + " was not found"));
        if (match.getStatus() != MatchStatus.SCHEDULED && match.getStatus() != MatchStatus.LIVE) {
            throw new InvalidMatchStateException("Only scheduled or live matches can be abandoned");
        }
        match.setStatus(MatchStatus.ABANDONED);
        match.setCompletedAt(LocalDateTime.now());
        match.setResultSummary("Match abandoned");
        innings.findFirstByMatchIdAndStatusOrderByInningsNumberDesc(id, InningsStatus.IN_PROGRESS)
                .ifPresent(active -> {
                    active.setStatus(InningsStatus.COMPLETED);
                    active.setCompletedAt(LocalDateTime.now());
                });
        return toResponse(match);
    }

    @Transactional
    public void delete(Long id) {
        Match match = matches.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Match " + id + " was not found"));
        if (match.getStatus() != MatchStatus.SCHEDULED
                || innings.countByMatchId(id) > 0
                || balls.countByMatchId(id) > 0) {
            throw new InvalidMatchStateException("Only scheduled matches without innings or balls can be deleted");
        }
        matches.delete(match);
    }

    @Transactional(readOnly = true)
    public Match requireMatch(Long id) {
        return matches.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Match " + id + " was not found"));
    }

    public static Innings newInnings(Match match, int number, Team batting, Team bowling) {
        Innings innings = new Innings();
        innings.setMatch(match);
        innings.setInningsNumber(number);
        innings.setBattingTeam(batting);
        innings.setBowlingTeam(bowling);
        innings.setTotalRuns(0);
        innings.setTotalWickets(0);
        innings.setLegalBalls(0);
        innings.setExtras(0);
        innings.setStatus(InningsStatus.IN_PROGRESS);
        innings.setStartedAt(LocalDateTime.now());
        return innings;
    }

    private void apply(Match match, MatchRequest request) {
        Team teamA = requireTeam(request.teamAId());
        Team teamB = requireTeam(request.teamBId());
        ensureTeamAvailableForFixture(teamA, match);
        ensureTeamAvailableForFixture(teamB, match);
        if (teamA.getId().equals(teamB.getId())) {
            throw new InvalidMatchStateException("A match must have two different teams");
        }
        Team tossWinner = requireTeam(request.tossWinnerId());
        if (!tossWinner.getId().equals(teamA.getId()) && !tossWinner.getId().equals(teamB.getId())) {
            throw new InvalidMatchStateException("Toss winner must be one of the match teams");
        }
        validateOvers(request.matchType(), request.totalOvers());
        match.setMatchName(request.matchName().trim());
        match.setTeamA(teamA);
        match.setTeamB(teamB);
        match.setVenue(request.venue().trim());
        match.setMatchType(request.matchType());
        match.setTotalOvers(request.totalOvers());
        match.setTossWinner(tossWinner);
        match.setTossDecision(request.tossDecision());
        match.setScheduledAt(request.scheduledAt());
    }

    private void ensureTeamAvailableForFixture(Team team, Match match) {
        if (team.isArchived()
                && (match.getTeamA() == null || !team.getId().equals(match.getTeamA().getId()))
                && (match.getTeamB() == null || !team.getId().equals(match.getTeamB().getId()))) {
            throw new InvalidMatchStateException("Archived teams cannot be added to a new fixture");
        }
    }

    private void validateOvers(MatchType type, Integer overs) {
        if ((type == MatchType.T20 && overs > 20)
                || (type == MatchType.ODI && overs > 50)
                || (type == MatchType.TEST && overs > 450)) {
            throw new InvalidMatchStateException("Overs exceed the maximum for " + type);
        }
    }

    private Team requireTeam(Long id) {
        return teams.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Team " + id + " was not found"));
    }

    private Team opposingTeam(Match match, Long teamId) {
        if (match.getTeamA().getId().equals(teamId)) {
            return match.getTeamB();
        }
        if (match.getTeamB().getId().equals(teamId)) {
            return match.getTeamA();
        }
        throw new InvalidMatchStateException("Team is not part of this match");
    }

    private MatchResponse toResponse(Match match) {
        MatchResponse.TeamSummary teamA = toSummary(match.getTeamA());
        MatchResponse.TeamSummary teamB = toSummary(match.getTeamB());
        return new MatchResponse(match.getId(), match.getMatchName(), teamA, teamB, match.getVenue(),
                match.getMatchType(), match.getTotalOvers(),
                match.getTossWinner() == null ? null : toSummary(match.getTossWinner()),
                match.getTossDecision(),
                match.getWinnerTeam() == null ? null : toSummary(match.getWinnerTeam()),
                match.getResultSummary(), match.getStatus(), match.getScheduledAt(),
                match.getStartedAt(), match.getCompletedAt(), match.getCreatedAt());
    }

    private MatchResponse.TeamSummary toSummary(Team team) {
        return new MatchResponse.TeamSummary(team.getId(), team.getTeamName(), team.getShortName());
    }
}
