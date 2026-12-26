package com.krikbuzz.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "krikbuzz.redis.pubsub.enabled", havingValue = "true", matchIfMissing = true)
public class RedisListenerRecovery {
    private static final Logger logger = LoggerFactory.getLogger(RedisListenerRecovery.class);
    private final RedisMessageListenerContainer container;
    private final ScheduledExecutorService recovery = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "redis-listener-recovery");
        thread.setDaemon(true);
        return thread;
    });

    public RedisListenerRecovery(@Qualifier("matchRedisListenerContainer")
                                 RedisMessageListenerContainer container) {
        this.container = container;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void startWhenReady() {
        recovery.scheduleWithFixedDelay(this::startIfStopped, 0, 5, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void shutdown() {
        recovery.shutdownNow();
    }

    private void startIfStopped() {
        if (container.isRunning()) return;
        try {
            container.start();
        } catch (RuntimeException exception) {
            logger.warn("Redis match-event listener is unavailable; retrying while the application remains online",
                    exception);
        }
    }
}
