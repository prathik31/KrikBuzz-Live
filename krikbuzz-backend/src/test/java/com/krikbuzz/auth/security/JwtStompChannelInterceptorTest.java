package com.krikbuzz.auth.security;

import com.krikbuzz.auth.entity.Role;
import com.krikbuzz.auth.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.BadCredentialsException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

class JwtStompChannelInterceptorTest {
    private static final String JWT_SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Test
    void authenticatesConnectWithExistingJwt() {
        JwtService jwtService = new JwtService(JWT_SECRET, 60_000);
        User user = User.builder()
                .name("Match Fan")
                .email("fan@example.com")
                .password("unused")
                .role(Role.FAN)
                .build();
        String token = jwtService.generateToken(user);
        JwtStompChannelInterceptor interceptor = new JwtStompChannelInterceptor(jwtService);

        Message<?> authenticated = interceptor.preSend(connectMessage("Bearer " + token), mock(MessageChannel.class));

        assertNotNull(StompHeaderAccessor.wrap(authenticated).getUser());
        assertEquals("fan@example.com", StompHeaderAccessor.wrap(authenticated).getUser().getName());
    }

    @Test
    void rejectsConnectWithoutBearerToken() {
        JwtStompChannelInterceptor interceptor =
                new JwtStompChannelInterceptor(new JwtService(JWT_SECRET, 60_000));

        assertThrows(BadCredentialsException.class, () ->
                interceptor.preSend(connectMessage(null), mock(MessageChannel.class)));
    }

    private Message<byte[]> connectMessage(String authorization) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (authorization != null) {
            accessor.setNativeHeader("Authorization", authorization);
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
