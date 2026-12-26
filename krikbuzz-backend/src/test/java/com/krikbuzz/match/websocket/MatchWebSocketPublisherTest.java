package com.krikbuzz.match.websocket;

import com.krikbuzz.match.dto.MatchDeliveryEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MatchWebSocketPublisherTest {
    @Mock
    private RedisMatchEventBridge redisMatchEventBridge;

    @Test
    void fansOutCommittedEventsLocallyAndAcrossRedis() {
        MatchWebSocketPublisher publisher = new MatchWebSocketPublisher(redisMatchEventBridge);
        MatchDeliveryEvent event = new MatchDeliveryEvent(
                2L, 3L, 4L, 1, 4, 1, "Tigers", null, null, null,
                1, 0, 1, 4, 0, null, 10L, 11L, null, null, null);

        publisher.publish(event);

        verify(redisMatchEventBridge).broadcastBall(event);
        verify(redisMatchEventBridge).publishBall(event);
    }
}
