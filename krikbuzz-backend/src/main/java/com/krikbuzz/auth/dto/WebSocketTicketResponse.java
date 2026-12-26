package com.krikbuzz.auth.dto;

public record WebSocketTicketResponse(String ticket, long expiresInSeconds) {
}
