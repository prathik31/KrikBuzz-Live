package com.krikbuzz.config;

import com.krikbuzz.match.websocket.RedisMatchEventBridge;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
@ConditionalOnProperty(name = "krikbuzz.redis.pubsub.enabled", havingValue = "true", matchIfMissing = true)
public class RedisMessagingConfig {
    @Bean
    public RedisMessageListenerContainer matchRedisListenerContainer(
            RedisConnectionFactory connectionFactory, RedisMatchEventBridge bridge) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.setAutoStartup(false);
        container.addMessageListener(bridge, new PatternTopic("krikbuzz:match:*:balls"));
        container.addMessageListener(bridge, new PatternTopic("krikbuzz:match:*:chat"));
        return container;
    }
}
