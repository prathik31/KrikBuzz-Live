package com.krikbuzz.match.websocket;

import com.krikbuzz.auth.service.WebSocketTicketService;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.service.MatchService;
import com.krikbuzz.match.service.MatchPublicIdResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;

import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class RawBallHandshakeInterceptorTest {
    @Mock
    private WebSocketTicketService ticketService;
    @Mock
    private MatchService matchService;
    @Mock
    private MatchPublicIdResolver matchIdResolver;
    @Mock
    private ServerHttpRequest request;
    @Mock
    private ServerHttpResponse response;
    @Mock
    private WebSocketHandler handler;

    private RawBallHandshakeInterceptor interceptor;
    private HttpHeaders headers;

    @BeforeEach
    void setUp() {
        interceptor = new RawBallHandshakeInterceptor(ticketService, matchService, matchIdResolver);
        headers = new HttpHeaders();
        headers.set("Sec-WebSocket-Protocol",
                RawBallHandshakeInterceptor.RAW_SUBPROTOCOL + ", krikbuzz.ticket.test-ticket");
        when(request.getHeaders()).thenReturn(headers);
        lenient().when(ticketService.consume("test-ticket")).thenReturn(
                new WebSocketTicketService.TicketPrincipal("fan@example.com", "FAN", Instant.now().plusSeconds(30)));
    }

    @Test
    void acceptsValidMatchAndDefaultsMissingCursorToZero() {
        when(matchService.requireMatch(7L)).thenReturn(new Match());
        when(matchIdResolver.resolve("7")).thenReturn(7L);
        when(request.getURI()).thenReturn(URI.create("ws://localhost/ws?matchId=7"));
        Map<String, Object> attributes = new HashMap<>();

        assertTrue(interceptor.beforeHandshake(request, response, handler, attributes));

        assertEquals(7L, attributes.get("matchId"));
        assertEquals(0L, attributes.get("since"));
        assertEquals("fan@example.com", attributes.get("authenticatedEmail"));
        verify(matchService).requireMatch(7L);
    }

    @Test
    void rejectsNegativeCursorAndUnknownMatch() {
        when(request.getURI()).thenReturn(URI.create("ws://localhost/ws?matchId=7&since=-1"));
        assertFalse(interceptor.beforeHandshake(request, response, handler, new HashMap<>()));
        verify(response).setStatusCode(HttpStatus.BAD_REQUEST);

        when(request.getURI()).thenReturn(URI.create("ws://localhost/ws?matchId=8"));
        when(matchIdResolver.resolve("8")).thenReturn(8L);
        when(matchService.requireMatch(8L)).thenThrow(new ResourceNotFoundException("Match 8 was not found"));
        assertFalse(interceptor.beforeHandshake(request, response, handler, new HashMap<>()));
        verify(response).setStatusCode(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectsConnectionsThatDoNotNegotiateRawProtocol() {
        headers.set("Sec-WebSocket-Protocol", "krikbuzz.ticket.test-ticket");

        assertFalse(interceptor.beforeHandshake(request, response, handler, new HashMap<>()));

        verify(response).setStatusCode(HttpStatus.BAD_REQUEST);
    }
}
