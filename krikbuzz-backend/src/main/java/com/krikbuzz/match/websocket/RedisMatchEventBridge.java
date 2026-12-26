package com.krikbuzz.match.websocket;

import com.krikbuzz.chat.ChatResponse;
import com.krikbuzz.match.dto.MatchDeliveryEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import tools.jackson.databind.ObjectMapper;

import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Component
public class RedisMatchEventBridge implements MessageListener {
    private static final Logger logger = LoggerFactory.getLogger(RedisMatchEventBridge.class);

    private final String origin = UUID.randomUUID().toString();
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final RawBallWebSocketHub rawHub;
    private final SimpMessagingTemplate messaging;
    private final ThreadPoolExecutor publisher = new ThreadPoolExecutor(1, 2, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(500), task -> {
                Thread thread = new Thread(task, "redis-match-publisher");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());

    public RedisMatchEventBridge(StringRedisTemplate redis, ObjectMapper objectMapper,
                                 RawBallWebSocketHub rawHub, SimpMessagingTemplate messaging) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.rawHub = rawHub;
        this.messaging = messaging;
    }

    public void publishBall(MatchDeliveryEvent event) {
        enqueue("krikbuzz:match:" + event.matchId() + ":balls",
                new BallEnvelope(origin, event));
    }

    public void publishChat(ChatResponse event) {
        enqueue("krikbuzz:match:" + event.matchId() + ":chat",
                new ChatEnvelope(origin, event));
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String channel = new String(message.getChannel(), StandardCharsets.UTF_8);
        String payload = new String(message.getBody(), StandardCharsets.UTF_8);
        try {
            if (channel.endsWith(":balls")) {
                BallEnvelope envelope = objectMapper.readValue(payload, BallEnvelope.class);
                if (!origin.equals(envelope.origin())) broadcastBall(envelope.event());
            } else if (channel.endsWith(":chat")) {
                ChatEnvelope envelope = objectMapper.readValue(payload, ChatEnvelope.class);
                if (!origin.equals(envelope.origin())) {
                    messaging.convertAndSend("/topic/matches/" + envelope.event().matchId() + "/chat",
                            envelope.event());
                }
            }
        } catch (RuntimeException exception) {
            logger.warn("Ignoring malformed Redis match event on {}", channel, exception);
        }
    }

    public void broadcastBall(MatchDeliveryEvent event) {
        messaging.convertAndSend("/topic/matches/" + event.matchId(), event);
        rawHub.publish(event);
    }

    @PreDestroy
    public void shutdown() {
        publisher.shutdownNow();
    }

    private void enqueue(String channel, Object envelope) {
        try {
            publisher.execute(() -> {
                try {
                    redis.convertAndSend(channel, objectMapper.writeValueAsString(envelope));
                } catch (RuntimeException exception) {
                    logger.warn("Redis event publish failed on {}; local clients were still served",
                            channel, exception);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException exception) {
            logger.warn("Redis event queue is full for {}; reconnecting clients can replay from MySQL", channel);
        }
    }

    public record BallEnvelope(String origin, MatchDeliveryEvent event) {
    }

    public record ChatEnvelope(String origin, ChatResponse event) {
    }
}
