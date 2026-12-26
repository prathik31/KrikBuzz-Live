package com.krikbuzz.config;

import com.krikbuzz.match.websocket.RawBallHandshakeInterceptor;
import com.krikbuzz.match.websocket.RawBallWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import java.util.Arrays;

@Configuration
@EnableWebSocket
public class RawBallWebSocketConfig implements WebSocketConfigurer {
    private final RawBallWebSocketHandler handler;
    private final RawBallHandshakeInterceptor handshakeInterceptor;
    private final String[] allowedOrigins;

    public RawBallWebSocketConfig(RawBallWebSocketHandler handler,
                                  RawBallHandshakeInterceptor handshakeInterceptor,
                                  @Value("${krikbuzz.allowed-origins:http://localhost:5173,http://127.0.0.1:5173}")
                                  String configuredOrigins) {
        this.handler = handler;
        this.handshakeInterceptor = handshakeInterceptor;
        this.allowedOrigins = Arrays.stream(configuredOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toArray(String[]::new);
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        DefaultHandshakeHandler handshakeHandler = new DefaultHandshakeHandler();
        handshakeHandler.setSupportedProtocols(RawBallHandshakeInterceptor.RAW_SUBPROTOCOL);
        registry.addHandler(handler, "/ws")
                .addInterceptors(handshakeInterceptor)
                .setHandshakeHandler(handshakeHandler)
                .setAllowedOrigins(allowedOrigins);
    }
}
