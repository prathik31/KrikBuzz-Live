package com.krikbuzz.chat;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class ChatPublisher {
    private final ApplicationEventPublisher eventPublisher;

    public ChatPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void publishAfterCommit(ChatResponse message) {
        eventPublisher.publishEvent(message);
    }
}
