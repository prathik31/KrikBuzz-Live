package com.krikbuzz.scoring.service;

import com.krikbuzz.ball.dto.BallEvent;
import com.krikbuzz.ball.dto.DeliveryRequest;
import com.krikbuzz.ball.entity.Ball;
import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.MatchStatus;
import com.krikbuzz.common.enums.MatchType;
import com.krikbuzz.common.enums.TossDecision;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.common.exception.InvalidDeliveryException;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.dto.MatchDeliveryEvent;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.repository.MatchRepository;
import com.krikbuzz.player.entity.Player;
import com.krikbuzz.player.repository.PlayerRepository;
import com.krikbuzz.team.entity.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScoringServiceTest {
    @Mock
    private InningsRepository inningsRepository;
    @Mock
    private MatchRepository matchRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private BallRepository ballRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private ScoringService service;
    private Innings innings;
    private Player striker;
    private Player nonStriker;
    private Player bowler;

    @BeforeEach
    void setUp() {
        service = new ScoringService(inningsRepository, matchRepository, playerRepository, ballRepository,
                eventPublisher);

        Team battingTeam = new Team();
        battingTeam.setId(1L);
        Team bowlingTeam = new Team();
        bowlingTeam.setId(2L);

        striker = player(10L, battingTeam);
        nonStriker = player(11L, battingTeam);
        Player thirdBatter = player(12L, battingTeam);
        bowler = player(20L, bowlingTeam);

        Match match = new Match();
        match.setId(100L);
        match.setTeamA(battingTeam);
        match.setTeamB(bowlingTeam);
        match.setMatchType(MatchType.T20);
        match.setTotalOvers(20);
        match.setTossDecision(TossDecision.BAT);
        match.setStatus(MatchStatus.LIVE);

        innings = new Innings();
        innings.setId(200L);
        innings.setMatch(match);
        innings.setBattingTeam(battingTeam);
        innings.setBowlingTeam(bowlingTeam);
        innings.setInningsNumber(1);
        innings.setStatus(InningsStatus.IN_PROGRESS);
        innings.setTotalRuns(0);
        innings.setTotalWickets(0);
        innings.setLegalBalls(0);
        innings.setExtras(0);

        when(inningsRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(innings));
        when(inningsRepository.findMatchIdByInningsId(200L)).thenReturn(Optional.of(100L));
        when(matchRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(match));
        when(playerRepository.findById(10L)).thenReturn(Optional.of(striker));
        when(playerRepository.findById(11L)).thenReturn(Optional.of(nonStriker));
        when(playerRepository.findById(20L)).thenReturn(Optional.of(bowler));
        lenient().when(playerRepository.findByTeamIdOrderByIdAsc(1L))
                .thenReturn(List.of(striker, nonStriker, thirdBatter));
        lenient().when(ballRepository.findFirstByInningsIdOrderBySequenceNumberDesc(200L))
                .thenReturn(Optional.empty());
        lenient().when(ballRepository.findFirstByMatchIdOrderBySequenceNumberDesc(100L))
                .thenReturn(Optional.empty());
        lenient().when(ballRepository.findByInningsIdOrderBySequenceNumberAsc(200L))
                .thenReturn(List.of());
        lenient().when(ballRepository.save(any(Ball.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void singleAddsOneRunAndRotatesStrike() {
        BallEvent result = service.recordDelivery(200L, delivery(1, 0, ExtraType.NONE, WicketType.NONE, null));

        assertEquals(1, innings.getTotalRuns());
        assertEquals(1, innings.getLegalBalls());
        assertEquals(nonStriker.getId(), result.nextStrikerId());
    }

    @Test
    void wideAddsAutomaticRunWithoutCountingLegalBall() {
        BallEvent result = service.recordDelivery(200L, delivery(0, 1, ExtraType.WIDE, WicketType.NONE, null));

        assertEquals(2, innings.getTotalRuns());
        assertEquals(2, innings.getExtras());
        assertEquals(0, innings.getLegalBalls());
        assertEquals(nonStriker.getId(), result.nextStrikerId());
    }

    @Test
    void noBallAddsPenaltyAndBatterRunsWithoutCountingLegalBall() {
        service.recordDelivery(200L, delivery(2, 0, ExtraType.NO_BALL, WicketType.NONE, null));

        assertEquals(3, innings.getTotalRuns());
        assertEquals(1, innings.getExtras());
        assertEquals(0, innings.getLegalBalls());
    }

    @Test
    void byeRunsAreExtrasAndDeliveryIsLegal() {
        service.recordDelivery(200L, delivery(0, 2, ExtraType.BYE, WicketType.NONE, null));

        assertEquals(2, innings.getTotalRuns());
        assertEquals(2, innings.getExtras());
        assertEquals(1, innings.getLegalBalls());
    }

    @Test
    void wicketReplacesDismissedBatterWithAnAvailablePlayer() {
        BallEvent result = service.recordDelivery(
                200L, delivery(0, 0, ExtraType.NONE, WicketType.BOWLED, striker.getId()));

        assertEquals(1, innings.getTotalWickets());
        assertEquals(12L, result.nextStrikerId());
    }

    @Test
    void reachingSecondInningsTargetCompletesMatch() {
        innings.setInningsNumber(2);
        innings.getMatch().setTeamA(innings.getBattingTeam());
        innings.getMatch().setTeamB(innings.getBowlingTeam());
        com.krikbuzz.innings.entity.Innings first = new Innings();
        first.setId(199L);
        first.setMatch(innings.getMatch());
        first.setBattingTeam(innings.getBowlingTeam());
        first.setBowlingTeam(innings.getBattingTeam());
        first.setTotalRuns(2);
        when(inningsRepository.findByMatchIdAndInningsNumber(100L, 1))
                .thenReturn(Optional.of(first));
        when(playerRepository.countByTeamId(innings.getBattingTeam().getId())).thenReturn(11L);

        service.recordDelivery(200L, delivery(3, 0, ExtraType.NONE, WicketType.NONE, null));

        assertEquals(InningsStatus.COMPLETED, innings.getStatus());
        assertEquals(MatchStatus.COMPLETED, innings.getMatch().getStatus());
        assertEquals(innings.getBattingTeam().getId(), innings.getMatch().getWinnerTeam().getId());
    }

    @Test
    void sixthLegalBallRotatesStrikeAtOverEnd() {
        innings.setLegalBalls(5);

        BallEvent result = service.recordDelivery(200L, delivery(0, 0, ExtraType.NONE, WicketType.NONE, null));

        assertEquals(6, innings.getLegalBalls());
        assertEquals(1, result.overNumber());
        assertEquals(6, result.ballNumber());
        assertEquals(nonStriker.getId(), result.nextStrikerId());
    }

    @Test
    void rejectsBowledDismissalOnWide() {
        DeliveryRequest invalid = delivery(0, 0, ExtraType.WIDE, WicketType.BOWLED, striker.getId());

        assertThrows(InvalidDeliveryException.class, () -> service.recordDelivery(200L, invalid));
    }

    @Test
    void savesDeliveryWithUniqueMatchSequence() {
        service.recordDelivery(200L, delivery(4, 0, ExtraType.NONE, WicketType.NONE, null));

        ArgumentCaptor<Ball> captor = ArgumentCaptor.forClass(Ball.class);
        verify(ballRepository).save(captor.capture());
        assertEquals(1L, captor.getValue().getSequenceNumber());
        assertEquals(4, captor.getValue().getTotalRuns());
    }

    @Test
    void publishesMatchDeliveryEventForRecordedDelivery() {
        service.recordDelivery(200L, delivery(4, 0, ExtraType.NONE, WicketType.NONE, null));

        ArgumentCaptor<MatchDeliveryEvent> captor = ArgumentCaptor.forClass(MatchDeliveryEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        MatchDeliveryEvent event = captor.getValue();
        assertEquals(100L, event.matchId());
        assertEquals(200L, event.inningsId());
        assertEquals(1L, event.sequenceNumber());
        assertEquals("Player 10", event.striker().fullName());
        assertEquals(4, event.currentScore());
        assertNotNull(event.delivery());
    }

    private Player player(Long id, Team team) {
        Player player = new Player();
        player.setId(id);
        player.setFullName("Player " + id);
        player.setTeam(team);
        return player;
    }

    private DeliveryRequest delivery(int batsmanRuns, int extraRuns, ExtraType extraType,
                                     WicketType wicketType, Long wicketPlayerId) {
        return new DeliveryRequest(striker.getId(), nonStriker.getId(), bowler.getId(),
                batsmanRuns, extraRuns, extraType, wicketType, wicketPlayerId, null);
    }
}
