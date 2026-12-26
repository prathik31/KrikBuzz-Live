package com.krikbuzz.match.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
public class RawBallWebSocketHandler extends TextWebSocketHandler {
    private static final Logger logger = LoggerFactory.getLogger(RawBallWebSocketHandler.class);
    private final RawBallWebSocketHub hub;

    public RawBallWebSocketHandler(RawBallWebSocketHub hub) {
        this.hub = hub;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Object matchId = session.getAttributes().get("matchId");
        Object since = session.getAttributes().get("since");
        if (matchId instanceof Long validMatchId && since instanceof Long validSince) {
            hub.register(session, validMatchId, validSince);
        } else {
            try {
                session.close(CloseStatus.BAD_DATA);
            } catch (java.io.IOException exception) {
                logger.debug("Unable to close raw WebSocket with invalid session attributes", exception);
                hub.disconnect(session.getId());
            }
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws java.io.IOException {
        session.close(CloseStatus.NOT_ACCEPTABLE.withReason("This endpoint only streams ball events"));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        hub.disconnect(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws java.io.IOException {
        logger.debug("Raw WebSocket transport failed for session {}", session.getId(), exception);
        hub.disconnect(session.getId());
        if (session.isOpen()) session.close(CloseStatus.SERVER_ERROR);
    }
}
