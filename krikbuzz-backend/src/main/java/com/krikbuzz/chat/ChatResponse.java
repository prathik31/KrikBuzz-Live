package com.krikbuzz.chat;

import java.time.LocalDateTime;

public record ChatResponse(
        Long id,
        Long matchId,
        Long senderId,
        String senderName,
        String text,
        LocalDateTime createdAt
) {
    static ChatResponse from(ChatMessage message) {
        return new ChatResponse(message.getId(), message.getMatch().getId(), message.getSender().getId(),
                message.getSender().getName(), message.getText(), message.getCreatedAt());
    }
}
