package com.krikbuzz.chat;

import com.krikbuzz.auth.repository.UserRepository;
import com.krikbuzz.common.exception.ResourceNotFoundException;
import com.krikbuzz.match.entity.Match;
import com.krikbuzz.match.repository.MatchRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class ChatService {
    private final ChatMessageRepository messages;
    private final MatchRepository matches;
    private final UserRepository users;
    private final ChatRateLimiter rateLimiter;
    private final ChatModerationProvider moderation;
    private final ChatPublisher publisher;

    public ChatService(ChatMessageRepository messages, MatchRepository matches, UserRepository users,
                       ChatRateLimiter rateLimiter, ChatModerationProvider moderation,
                       ChatPublisher publisher) {
        this.messages = messages;
        this.matches = matches;
        this.users = users;
        this.rateLimiter = rateLimiter;
        this.moderation = moderation;
        this.publisher = publisher;
    }

    @Transactional
    public ChatResponse send(Long matchId, String email, ChatRequest request) {
        Match match = matches.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match " + matchId + " was not found"));
        var sender = users.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user was not found"));
        String text = request.text().trim();
        if (text.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message text is required");
        final boolean allowedByRateLimit;
        try {
            allowedByRateLimit = rateLimiter.tryAcquire(matchId, sender.getId());
        } catch (RedisConnectionFailureException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Chat rate limiting is temporarily unavailable; message was not saved", exception);
        }
        if (!allowedByRateLimit) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "You can send at most 5 messages per match every 10 seconds");
        }
        if (!moderation.isAllowed(text)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Message was rejected by chat moderation");
        }
        ChatMessage message = new ChatMessage();
        message.setMatch(match);
        message.setSender(sender);
        message.setText(text);
        ChatResponse response = ChatResponse.from(messages.saveAndFlush(message));
        publisher.publishAfterCommit(response);
        return response;
    }

    @Transactional(readOnly = true)
    public List<ChatResponse> history(Long matchId, int limit) {
        if (!matches.existsById(matchId)) throw new ResourceNotFoundException("Match " + matchId + " was not found");
        List<ChatResponse> result = new ArrayList<>(messages
                .latestForMatch(matchId, PageRequest.of(0, Math.min(Math.max(limit, 1), 200)))
                .stream().map(ChatResponse::from).toList());
        Collections.reverse(result);
        return result;
    }
}
