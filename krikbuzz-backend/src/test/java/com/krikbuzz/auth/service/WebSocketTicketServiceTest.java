package com.krikbuzz.auth.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WebSocketTicketServiceTest {
    @Test
    void issuesShortLivedSingleUseTicketForAuthenticatedFan() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        Map<String, String> tickets = new HashMap<>();
        when(redis.opsForValue()).thenReturn(values);
        org.mockito.Mockito.doAnswer(invocation -> {
            tickets.put(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(values).set(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), ArgumentMatchers.any(Duration.class));
        when(redis.execute(ArgumentMatchers.any(DefaultRedisScript.class),
                ArgumentMatchers.<String>anyList())).thenAnswer(invocation -> {
            List<String> keys = invocation.getArgument(1);
            return tickets.remove(keys.get(0));
        });
        WebSocketTicketService service = new WebSocketTicketService(redis);
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "fan@example.com", null, List.of(new SimpleGrantedAuthority("ROLE_FAN")));

        var response = service.issue(authentication);
        var principal = service.consume(response.ticket());

        assertEquals(30, response.expiresInSeconds());
        assertEquals("fan@example.com", principal.email());
        assertEquals("FAN", principal.role());
        assertNotNull(principal.expiresAt());
        assertNull(service.consume(response.ticket()));
    }
}
