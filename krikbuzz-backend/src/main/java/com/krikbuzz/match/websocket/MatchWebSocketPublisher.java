package com.krikbuzz.match.websocket;

import com.krikbuzz.match.dto.MatchDeliveryEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class MatchWebSocketPublisher {
    private final RedisMatchEventBridge redisMatchEventBridge;

    public MatchWebSocketPublisher(RedisMatchEventBridge redisMatchEventBridge) {
        this.redisMatchEventBridge = redisMatchEventBridge;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(MatchDeliveryEvent event) {
        redisMatchEventBridge.broadcastBall(event);
        redisMatchEventBridge.publishBall(event);
    }
}
