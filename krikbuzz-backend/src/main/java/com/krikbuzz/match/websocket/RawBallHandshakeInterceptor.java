package com.krikbuzz.match.websocket;

import com.krikbuzz.auth.service.WebSocketTicketService;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.match.service.MatchService;
import com.krikbuzz.match.service.MatchPublicIdResolver;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Component
public class RawBallHandshakeInterceptor implements HandshakeInterceptor {
    public static final String RAW_SUBPROTOCOL = "krikbuzz.raw.v1";
    private static final String TICKET_PROTOCOL_PREFIX = "krikbuzz.ticket.";

    private final WebSocketTicketService ticketService;
    private final MatchService matchService;
    private final MatchPublicIdResolver matchIdResolver;

    public RawBallHandshakeInterceptor(WebSocketTicketService ticketService, MatchService matchService,
                                       MatchPublicIdResolver matchIdResolver) {
        this.ticketService = ticketService;
        this.matchService = matchService;
        this.matchIdResolver = matchIdResolver;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        List<String> protocols = request.getHeaders().getOrEmpty("Sec-WebSocket-Protocol").stream()
                .flatMap(value -> Arrays.stream(value.split(",")))
                .map(String::trim)
                .toList();
        if (!protocols.contains(RAW_SUBPROTOCOL)) {
            return reject(response, HttpStatus.BAD_REQUEST);
        }

        String ticket = protocols.stream()
                .filter(protocol -> protocol.startsWith(TICKET_PROTOCOL_PREFIX))
                .map(protocol -> protocol.substring(TICKET_PROTOCOL_PREFIX.length()))
                .findFirst()
                .orElse(null);
        WebSocketTicketService.TicketPrincipal principal = ticketService.consume(ticket);
        if (principal == null) {
            return reject(response, HttpStatus.UNAUTHORIZED);
        }

        Map<String, List<String>> query = UriComponentsBuilder.fromUri(request.getURI())
                .build()
                .getQueryParams();
        String publicMatchId = singleString(query, "matchId");
        Long since = singleLong(query, "since", 0L);
        if (publicMatchId == null || since == null || since < 0) {
            return reject(response, HttpStatus.BAD_REQUEST);
        }
        Long matchId;
        try {
            matchId = matchIdResolver.resolve(publicMatchId);
            matchService.requireMatch(matchId);
        } catch (ResourceNotFoundException exception) {
            return reject(response, HttpStatus.NOT_FOUND);
        }

        attributes.put("matchId", matchId);
        attributes.put("since", since);
        attributes.put("authenticatedEmail", principal.email());
        attributes.put("authenticatedRole", principal.role());
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }

    private Long singleLong(Map<String, List<String>> query, String name, Long defaultValue) {
        List<String> values = query.get(name);
        if (values == null) return defaultValue;
        if (values.size() != 1) return null;
        try {
            return Long.parseLong(values.get(0));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String singleString(Map<String, List<String>> query, String name) {
        List<String> values = query.get(name);
        return values == null || values.size() != 1 || values.get(0).isBlank() ? null : values.get(0);
    }

    private boolean reject(ServerHttpResponse response, HttpStatus status) {
        response.setStatusCode(status);
        return false;
    }
}
