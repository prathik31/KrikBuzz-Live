package com.krikbuzz.chat;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ChatRateLimiter {
    private static final long WINDOW_MILLIS = 10_000;
    private static final DefaultRedisScript<Long> SCRIPT = new DefaultRedisScript<>("""
            local now = tonumber(ARGV[1])
            local cutoff = now - tonumber(ARGV[2])
            redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', cutoff)
            if redis.call('ZCARD', KEYS[1]) >= tonumber(ARGV[3]) then return 0 end
            redis.call('ZADD', KEYS[1], now, ARGV[4])
            redis.call('PEXPIRE', KEYS[1], ARGV[2])
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;

    public ChatRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean tryAcquire(Long matchId, Long userId) {
        long now = Instant.now().toEpochMilli();
        Long accepted = redis.execute(SCRIPT,
                List.of("krikbuzz:rate:chat:" + matchId + ":" + userId),
                Long.toString(now), Long.toString(WINDOW_MILLIS), "5", now + ":" + UUID.randomUUID());
        return Long.valueOf(1).equals(accepted);
    }
}
