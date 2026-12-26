package com.krikbuzz.match.websocket;

import com.krikbuzz.ball.dto.BallResponse;
import com.krikbuzz.common.enums.ExtraType;
import com.krikbuzz.common.enums.InningsStatus;
import com.krikbuzz.common.enums.WicketType;
import com.krikbuzz.match.dto.MatchBallReplayListResponse;
import com.krikbuzz.match.dto.MatchBallReplayResponse;
import com.krikbuzz.match.dto.MatchDeliveryEvent;
import com.krikbuzz.match.service.MatchQueryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class RawBallWebSocketHubTest {
    @Mock
    private MatchQueryService queryService;

    private RawBallWebSocketHub hub;

    @AfterEach
    void tearDown() {
        if (hub != null) hub.shutdown();
    }

    @Test
    void buffersLiveBallsDuringReplayAndSendsEachSequenceOnceInOrder() throws Exception {
        hub = new RawBallWebSocketHub(queryService, new ObjectMapper());
        CountDownLatch replayStarted = new CountDownLatch(1);
        CountDownLatch continueReplay = new CountDownLatch(1);
        when(queryService.replayBalls(2L, 10L)).thenAnswer(invocation -> {
            replayStarted.countDown();
            if (!continueReplay.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting to release replay");
            }
            return new MatchBallReplayListResponse(List.of(
                    replayBall(11L), replayBall(12L)));
        });

        List<String> messages = new CopyOnWriteArrayList<>();
        CountDownLatch delivered = new CountDownLatch(3);
        WebSocketSession session = recordingSession("match-2-session", messages, delivered);
        hub.register(session, 2L, 10L);
        assertTrue(replayStarted.await(5, TimeUnit.SECONDS));

        hub.publish(event(13L, 2L));
        hub.publish(event(12L, 2L));
        hub.publish(event(11L, 2L));
        continueReplay.countDown();

        assertTrue(delivered.await(5, TimeUnit.SECONDS));
        assertEquals(List.of(11L, 12L, 13L), messages.stream()
                .map(message -> new ObjectMapper().readTree(message).get("seq").asLong())
                .toList());
    }

    @Test
    void broadcastsOnlyToClientsSubscribedToTheEventMatch() throws Exception {
        hub = new RawBallWebSocketHub(queryService, new ObjectMapper());
        CountDownLatch replayStarted = new CountDownLatch(2);
        when(queryService.replayBalls(anyLong(), anyLong())).thenAnswer(invocation -> {
            replayStarted.countDown();
            return new MatchBallReplayListResponse(List.of());
        });

        List<String> firstMessages = new CopyOnWriteArrayList<>();
        List<String> secondMessages = new CopyOnWriteArrayList<>();
        CountDownLatch delivered = new CountDownLatch(1);
        hub.register(recordingSession("first-match", firstMessages, delivered), 2L, 0L);
        hub.register(recordingSession("second-match", secondMessages, new CountDownLatch(1)), 3L, 0L);
        assertTrue(replayStarted.await(5, TimeUnit.SECONDS));

        hub.publish(event(1L, 2L));

        assertTrue(delivered.await(5, TimeUnit.SECONDS));
        assertEquals(1, firstMessages.size());
        assertEquals(List.of(), secondMessages);
    }

    private WebSocketSession recordingSession(String id, List<String> messages, CountDownLatch delivered)
            throws Exception {
        WebSocketSession session = org.mockito.Mockito.mock(WebSocketSession.class);
        when(session.getId()).thenReturn(id);
        lenient().when(session.isOpen()).thenReturn(true);
        lenient().doAnswer(invocation -> {
            TextMessage message = invocation.getArgument(0);
            messages.add(message.getPayload());
            delivered.countDown();
            return null;
        }).when(session).sendMessage(any(TextMessage.class));
        return session;
    }

    private MatchBallReplayResponse replayBall(long sequence) {
        return new MatchBallReplayResponse(sequence, 1, 1, (int) (sequence - 10),
                "Rohit Sharma", "Travis Head", 1, 0, "One run.");
    }

    private MatchDeliveryEvent event(long sequence, long matchId) {
        var striker = new BallResponse.PlayerSummary(1L, "Rohit Sharma");
        var bowler = new BallResponse.PlayerSummary(2L, "Travis Head");
        var delivery = new BallResponse(1L, matchId, 5L, sequence, 1, 1,
                striker, striker, bowler, 1, 0, 1, ExtraType.NONE, WicketType.NONE,
                null, true, "One run.", LocalDateTime.now());
        return new MatchDeliveryEvent(matchId, 5L, sequence, 1, 1, 1, "India",
                striker, striker, bowler, 1, 0, (int) sequence, 1, 0,
                InningsStatus.IN_PROGRESS, 1L, 2L, striker, striker, delivery);
    }
}
