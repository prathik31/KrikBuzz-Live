package com.krikbuzz.chat;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import com.krikbuzz.match.websocket.RedisMatchEventBridge;

@Component
public class ChatWebSocketPublisher {
    private final SimpMessagingTemplate messaging;
    private final RedisMatchEventBridge redisBridge;

    public ChatWebSocketPublisher(SimpMessagingTemplate messaging, RedisMatchEventBridge redisBridge) {
        this.messaging = messaging;
        this.redisBridge = redisBridge;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ChatResponse message) {
        messaging.convertAndSend("/topic/matches/" + message.matchId() + "/chat", message);
        redisBridge.publishChat(message);
    }
}
