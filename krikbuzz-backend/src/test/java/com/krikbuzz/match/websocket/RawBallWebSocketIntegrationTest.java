package com.krikbuzz.match.websocket;

import com.krikbuzz.auth.service.WebSocketTicketService;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.match.dto.MatchBallReplayListResponse;
import com.krikbuzz.match.dto.MatchScorecardResponse;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.service.MatchPublicIdResolver;
import com.krikbuzz.match.service.MatchQueryService;
import com.krikbuzz.match.service.MatchService;
import com.krikbuzz.krikbuzz_backend.KrikbuzzBackendApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = KrikbuzzBackendApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                "krikbuzz.demo.enabled=false",
                "krikbuzz.redis.pubsub.enabled=false"
        })
@AutoConfigureMockMvc
class RawBallWebSocketIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @LocalServerPort
    private int port;

    @MockitoBean
    private WebSocketTicketService tickets;
    @MockitoBean
    private MatchPublicIdResolver matchIds;
    @MockitoBean
    private MatchService matches;
    @MockitoBean
    private MatchQueryService queries;

    @BeforeEach
    void setUp() {
        when(tickets.consume("integration-ticket")).thenReturn(
                new WebSocketTicketService.TicketPrincipal("fan@example.com", "FAN", Instant.now().plusSeconds(30)));
        when(matchIds.resolve("2")).thenReturn(2L);
        when(matches.requireMatch(2L)).thenReturn(new Match());
        when(queries.replayBalls(2L, 0L)).thenReturn(new MatchBallReplayListResponse(List.of()));
    }

    @Test
    void acceptsAnAuthenticatedNativeWebSocketHandshake() throws Exception {
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.setSecWebSocketProtocol(List.of(
                RawBallHandshakeInterceptor.RAW_SUBPROTOCOL,
                "krikbuzz.ticket.integration-ticket"));
        headers.setOrigin("http://localhost:5173");

        WebSocketSession session = new StandardWebSocketClient().execute(
                        new TextWebSocketHandler() {
                            @Override
                            protected void handleTextMessage(WebSocketSession session, TextMessage message) {
                            }
                        },
                        headers,
                        URI.create("ws://localhost:" + port + "/ws?matchId=2&since=0"))
                .get(15, TimeUnit.SECONDS);

        assertTrue(session.isOpen());
        session.close();
    }

    @Test
    void publicDemoScorecardCanBeReadWithoutAnAccount() throws Exception {
        when(matchIds.resolve("demo")).thenReturn(2L);
        when(queries.scorecard(2L)).thenReturn(new MatchScorecardResponse(null, List.of()));

        mockMvc.perform(get("/api/matches/demo/scorecard"))
                .andExpect(status().isOk());
    }
}
