package com.krikbuzz.commentary;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class CommentaryWebSocketPublisher {
    private final SimpMessagingTemplate messaging;

    public CommentaryWebSocketPublisher(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(CommentaryResponse response) {
        messaging.convertAndSend("/topic/matches/" + response.matchId() + "/commentary", response);
    }
}
