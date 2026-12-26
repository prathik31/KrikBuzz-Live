package com.krikbuzz.demo;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Service
public class DemoMatchLock {
    private static final String KEY = "krikbuzz:lock:demo-simulator";
    private static final Duration LEASE = Duration.ofSeconds(30);
    private static final DefaultRedisScript<Long> RENEW = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
              return redis.call('PEXPIRE', KEYS[1], ARGV[2])
            end
            return 0
            """, Long.class);
    private static final DefaultRedisScript<Long> RELEASE = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
              return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;

    public DemoMatchLock(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean acquireOrRenew(String owner) {
        Boolean acquired = redis.opsForValue().setIfAbsent(KEY, owner, LEASE);
        if (Boolean.TRUE.equals(acquired)) return true;
        return Long.valueOf(1).equals(redis.execute(RENEW, List.of(KEY), owner,
                Long.toString(LEASE.toMillis())));
    }

    public void release(String owner) {
        redis.execute(RELEASE, List.of(KEY), owner);
    }
}
