package com.krikbuzz.match.websocket;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.socket.WebSocketSession;

import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RawBallWebSocketHandlerTest {
    @Mock
    private RawBallWebSocketHub hub;

    @Mock
    private WebSocketSession session;

    @Test
    void registersEstablishedConnectionUsingValidatedHandshakeAttributes() {
        when(session.getAttributes()).thenReturn(Map.of("matchId", 2L, "since", 10L));
        RawBallWebSocketHandler handler = new RawBallWebSocketHandler(hub);

        handler.afterConnectionEstablished(session);

        verify(hub).register(session, 2L, 10L);
    }
}
