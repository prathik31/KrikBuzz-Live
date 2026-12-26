package com.krikbuzz.auth.service;

import com.krikbuzz.auth.dto.WebSocketTicketResponse;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

@Service
public class WebSocketTicketService {
    private static final long TICKET_LIFETIME_SECONDS = 30;
    private static final String KEY_PREFIX = "krikbuzz:ws:ticket:";
    private static final DefaultRedisScript<String> CONSUME_SCRIPT = new DefaultRedisScript<>("""
            local value = redis.call('GET', KEYS[1])
            if value then redis.call('DEL', KEYS[1]) end
            return value
            """, String.class);

    private final SecureRandom secureRandom = new SecureRandom();
    private final StringRedisTemplate redis;

    public WebSocketTicketService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public WebSocketTicketResponse issue(Authentication authentication) {
        String role = authorizedRole(authentication);
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String email = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(authentication.getName().getBytes(StandardCharsets.UTF_8));
        String value = email + "." + role + "." + Instant.now().plusSeconds(TICKET_LIFETIME_SECONDS).toEpochMilli();
        try {
            redis.opsForValue().set(KEY_PREFIX + ticket, value, Duration.ofSeconds(TICKET_LIFETIME_SECONDS));
        } catch (RedisConnectionFailureException exception) {
            throw unavailable(exception);
        }
        return new WebSocketTicketResponse(ticket, TICKET_LIFETIME_SECONDS);
    }

    public TicketPrincipal consume(String ticket) {
        if (ticket == null || ticket.isBlank()) return null;
        try {
            String value = redis.execute(CONSUME_SCRIPT, List.of(KEY_PREFIX + ticket));
            if (value == null) return null;
            String[] fields = value.split("\\.", 3);
            if (fields.length != 3) return null;
            Instant expiresAt = Instant.ofEpochMilli(Long.parseLong(fields[2]));
            if (!Instant.now().isBefore(expiresAt)) return null;
            String email = new String(Base64.getUrlDecoder().decode(fields[0]), StandardCharsets.UTF_8);
            return new TicketPrincipal(email, fields[1], expiresAt);
        } catch (RedisConnectionFailureException exception) {
            throw unavailable(exception);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private String authorizedRole(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        return authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .filter(authority -> authority.equals("ROLE_FAN") || authority.equals("ROLE_ADMIN"))
                .map(authority -> authority.substring("ROLE_".length()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Only FAN and ADMIN users may connect"));
    }

    private ResponseStatusException unavailable(RedisConnectionFailureException cause) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "WebSocket authentication is temporarily unavailable", cause);
    }

    public record TicketPrincipal(String email, String role, Instant expiresAt) {
    }
}
