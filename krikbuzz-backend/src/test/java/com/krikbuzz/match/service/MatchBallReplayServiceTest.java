package com.krikbuzz.match.service;

import com.krikbuzz.ball.entity.Ball;
import com.krikbuzz.ball.repository.BallRepository;
import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.innings.entity.Innings;
import com.krikbuzz.innings.repository.InningsRepository;
import com.krikbuzz.match.dto.MatchBallReplayResponse;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.player.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatchBallReplayServiceTest {
    @Mock
    private MatchService matchService;
    @Mock
    private InningsRepository inningsRepository;
    @Mock
    private BallRepository ballRepository;
    @InjectMocks
    private MatchQueryService service;

    @Test
    void returnsEmptyReplayForMatchWithoutBalls() {
        when(matchService.requireMatch(20L)).thenReturn(new Match());
        when(ballRepository.findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(20L, 0L))
                .thenReturn(List.of());

        var response = service.replayBalls(20L, 0);

        assertEquals(List.of(), response.balls());
        verify(ballRepository).findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(20L, 0L);
    }

    @Test
    void mapsAscendingDeliveriesAcrossInningsIncludingIllegalBallsAndWickets() {
        when(matchService.requireMatch(20L)).thenReturn(new Match());
        when(ballRepository.findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(20L, 0L))
                .thenReturn(List.of(
                        ball(1L, 1, 1, 1, "Rohit Sharma", "Travis Head", 1,
                                ExtraType.NONE, WicketType.NONE, true),
                        ball(2L, 1, 1, 2, "Rohit Sharma", "Travis Head", 2,
                                ExtraType.WIDE, WicketType.NONE, false),
                        ball(3L, 2, 1, 1, "David Warner", "Jasprit Bumrah", 0,
                                ExtraType.NONE, WicketType.BOWLED, true)));

        var response = service.replayBalls(20L, 0);

        assertEquals(List.of(1L, 2L, 3L), response.balls().stream().map(MatchBallReplayResponse::seq).toList());
        assertEquals(1, response.balls().get(0).innings());
        assertEquals("Rohit Sharma", response.balls().get(0).striker());
        assertEquals("Travis Head", response.balls().get(0).bowler());
        assertEquals(1, response.balls().get(0).runs());
        assertEquals(0, response.balls().get(0).wickets());
        assertEquals(2, response.balls().get(1).runs());
        assertEquals(0, response.balls().get(1).wickets());
        assertEquals(2, response.balls().get(2).innings());
        assertEquals(1, response.balls().get(2).wickets());
        verify(ballRepository).findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(20L, 0L);
    }

    @Test
    void passesSinceCursorAndDoesNotQueryWhenMatchDoesNotExist() {
        when(matchService.requireMatch(20L)).thenReturn(new Match());
        when(ballRepository.findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(20L, 2L))
                .thenReturn(List.of(ball(3L, 2, 1, 1, "Batter", "Bowler", 4,
                        ExtraType.NONE, WicketType.NONE, true)));

        var response = service.replayBalls(20L, 2);

        assertEquals(List.of(3L), response.balls().stream().map(MatchBallReplayResponse::seq).toList());
        verify(ballRepository).findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(20L, 2L);

        when(matchService.requireMatch(404L))
                .thenThrow(new ResourceNotFoundException("Match 404 was not found"));
        assertThrows(ResourceNotFoundException.class, () -> service.replayBalls(404L, 0));
        verify(ballRepository, never())
                .findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(404L, 0L);
    }

    private Ball ball(long sequence, int inningsNumber, int overNumber, int ballNumber,
                      String strikerName, String bowlerName, int runs, ExtraType extraType,
                      WicketType wicketType, boolean legal) {
        Innings innings = new Innings();
        innings.setInningsNumber(inningsNumber);

        Player striker = new Player();
        striker.setFullName(strikerName);
        Player bowler = new Player();
        bowler.setFullName(bowlerName);

        Ball ball = new Ball();
        ball.setSequenceNumber(sequence);
        ball.setInnings(innings);
        ball.setOverNumber(overNumber);
        ball.setBallNumber(ballNumber);
        ball.setStriker(striker);
        ball.setBowler(bowler);
        ball.setTotalRuns(runs);
        ball.setExtraType(extraType);
        ball.setWicketType(wicketType);
        ball.setLegalDelivery(legal);
        ball.setCommentary("Recorded delivery " + sequence);
        return ball;
    }
}
