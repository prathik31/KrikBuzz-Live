package com.krikbuzz.chat;

import com.krikbuzz.auth.entity.User;
import com.krikbuzz.auth.repository.UserRepository;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.repository.MatchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {
    @Mock
    private ChatMessageRepository messages;
    @Mock
    private MatchRepository matches;
    @Mock
    private UserRepository users;
    @Mock
    private ChatRateLimiter rateLimiter;
    @Mock
    private ChatModerationProvider moderation;
    @Mock
    private ChatPublisher publisher;

    private ChatService service;

    @BeforeEach
    void setUp() {
        service = new ChatService(messages, matches, users, rateLimiter, moderation, publisher);
        Match match = new Match();
        match.setId(5L);
        User user = new User();
        user.setId(8L);
        user.setName("Fan One");
        user.setEmail("fan@example.com");
        lenient().when(matches.findById(5L)).thenReturn(Optional.of(match));
        lenient().when(users.findByEmail("fan@example.com")).thenReturn(Optional.of(user));
        lenient().when(rateLimiter.tryAcquire(5L, 8L)).thenReturn(true);
        lenient().when(moderation.isAllowed("India needs 40 runs!")).thenReturn(true);
        lenient().when(messages.saveAndFlush(any(ChatMessage.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void persistsAndPublishesOnlyModeratedChat() {
        ChatResponse response = service.send(5L, "fan@example.com",
                new ChatRequest("  India needs 40 runs!  "));

        assertEquals("India needs 40 runs!", response.text());
        assertEquals("Fan One", response.senderName());
        verify(messages).saveAndFlush(any(ChatMessage.class));
        verify(publisher).publishAfterCommit(response);
    }

    @Test
    void rejectsMessagesWhenRedisRateLimitIsExceeded() {
        when(rateLimiter.tryAcquire(5L, 8L)).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.send(5L, "fan@example.com", new ChatRequest("India needs 40 runs!")));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatusCode());
        verify(messages, never()).saveAndFlush(any(ChatMessage.class));
    }

    @Test
    void rejectsMessagesFlaggedByModeration() {
        when(moderation.isAllowed("India needs 40 runs!")).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.send(5L, "fan@example.com", new ChatRequest("India needs 40 runs!")));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, exception.getStatusCode());
        verify(messages, never()).saveAndFlush(any(ChatMessage.class));
        verify(publisher, never()).publishAfterCommit(any(ChatResponse.class));
    }
}
