package com.krikbuzz.ball.repository;

import com.krikbuzz.ball.entity.Ball;
import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.enums.PlayerRole;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.krikbuzz_backend.KrikbuzzBackendApplication;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.repository.MatchRepository;
import com.krikbuzz.player.entity.Player;
import com.krikbuzz.player.repository.PlayerRepository;
import com.krikbuzz.team.entity.Team;
import com.krikbuzz.team.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest(classes = KrikbuzzBackendApplication.class,
        properties = "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Transactional
class BallReplayRepositoryTest {
    @Autowired
    private BallRepository ballRepository;
    @Autowired
    private InningsRepository inningsRepository;
    @Autowired
    private MatchRepository matchRepository;
    @Autowired
    private PlayerRepository playerRepository;
    @Autowired
    private TeamRepository teamRepository;

    @Test
    void filtersByMatchAndCursorAcrossInningsInSequenceOrderIncludingIllegalDeliveries() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        Team teamA = team("Replay A " + suffix, "RA" + suffix);
        Team teamB = team("Replay B " + suffix, "RB" + suffix);
        teamA = teamRepository.saveAndFlush(teamA);
        teamB = teamRepository.saveAndFlush(teamB);

        Match match = match("Replay match " + suffix, teamA, teamB);
        Match otherMatch = match("Other match " + suffix, teamA, teamB);
        match = matchRepository.saveAndFlush(match);
        otherMatch = matchRepository.saveAndFlush(otherMatch);

        Player batterA = player("Replay batter A " + suffix, teamA);
        Player batterB = player("Replay batter B " + suffix, teamB);
        Player bowlerA = player("Replay bowler A " + suffix, teamA);
        Player bowlerB = player("Replay bowler B " + suffix, teamB);
        playerRepository.saveAllAndFlush(List.of(batterA, batterB, bowlerA, bowlerB));

        Innings firstInnings = innings(match, 1, teamA, teamB);
        Innings secondInnings = innings(match, 2, teamB, teamA);
        Innings otherMatchInnings = innings(otherMatch, 1, teamA, teamB);
        inningsRepository.saveAllAndFlush(List.of(firstInnings, secondInnings, otherMatchInnings));

        ballRepository.saveAllAndFlush(List.of(
                ball(match, firstInnings, 1, batterA, bowlerB, 1,
                        ExtraType.NONE, true, WicketType.NONE),
                ball(match, firstInnings, 2, batterA, bowlerB, 2,
                        ExtraType.WIDE, false, WicketType.NONE),
                ball(match, secondInnings, 3, batterB, bowlerA, 0,
                        ExtraType.NONE, true, WicketType.BOWLED),
                ball(otherMatch, otherMatchInnings, 1, batterA, bowlerB, 6,
                        ExtraType.NONE, true, WicketType.NONE)));

        List<Ball> allMatchBalls =
                ballRepository.findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
                        match.getId(), 0L);
        List<Ball> afterSequenceTwo =
                ballRepository.findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
                        match.getId(), 2L);
        List<Ball> matchWithoutDeliveries =
                ballRepository.findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
                        -1L, 0L);

        assertEquals(List.of(1L, 2L, 3L),
                allMatchBalls.stream().map(Ball::getSequenceNumber).toList());
        assertEquals(2, allMatchBalls.get(1).getTotalRuns());
        assertFalse(allMatchBalls.get(1).getLegalDelivery());
        assertEquals(2, allMatchBalls.get(2).getInnings().getInningsNumber());
        assertEquals(List.of(3L),
                afterSequenceTwo.stream().map(Ball::getSequenceNumber).toList());
        assertEquals(List.of(), matchWithoutDeliveries);
    }

    private Team team(String name, String shortName) {
        Team team = new Team();
        team.setTeamName(name);
        team.setShortName(shortName);
        team.setCountry("Test");
        return team;
    }

    private Match match(String name, Team teamA, Team teamB) {
        Match match = new Match();
        match.setMatchName(name);
        match.setTeamA(teamA);
        match.setTeamB(teamB);
        match.setVenue("Test ground");
        match.setMatchType(MatchType.T20);
        match.setTotalOvers(20);
        match.setStatus(MatchStatus.LIVE);
        return match;
    }

    private Player player(String name, Team team) {
        Player player = new Player();
        player.setFullName(name);
        player.setCountry("Test");
        player.setRole(PlayerRole.BATSMAN);
        player.setTeam(team);
        return player;
    }

    private Innings innings(Match match, int number, Team batting, Team bowling) {
        Innings innings = new Innings();
        innings.setMatch(match);
        innings.setInningsNumber(number);
        innings.setBattingTeam(batting);
        innings.setBowlingTeam(bowling);
        innings.setStatus(InningsStatus.IN_PROGRESS);
        return innings;
    }

    private Ball ball(Match match, Innings innings, long sequence, Player striker, Player bowler,
                      int totalRuns, ExtraType extraType, boolean legal, WicketType wicketType) {
        Ball ball = new Ball();
        ball.setMatch(match);
        ball.setInnings(innings);
        ball.setSequenceNumber(sequence);
        ball.setOverNumber(1);
        ball.setBallNumber((int) sequence);
        ball.setStriker(striker);
        ball.setNonStriker(striker);
        ball.setBowler(bowler);
        ball.setBatsmanRuns(extraType == ExtraType.WIDE ? 0 : totalRuns);
        ball.setExtraRuns(extraType == ExtraType.WIDE ? totalRuns - 1 : 0);
        ball.setTotalRuns(totalRuns);
        ball.setExtraType(extraType);
        ball.setWicketType(wicketType);
        ball.setLegalDelivery(legal);
        ball.setCommentary("Test replay ball");
        return ball;
    }
}
