package com.krikbuzz.match.websocket;

import com.krikbuzz.match.dto.MatchBallReplayResponse;
import com.krikbuzz.match.dto.MatchDeliveryEvent;
import com.krikbuzz.match.service.MatchQueryService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class RawBallWebSocketHub {
    private static final Logger logger = LoggerFactory.getLogger(RawBallWebSocketHub.class);
    private static final int MAX_CONNECTIONS = 2_000;
    private static final int MAX_PENDING_BALLS_PER_CONNECTION = 512;
    private static final CloseStatus RECONNECT_REQUIRED =
            new CloseStatus(1013, "Reconnect from the last received sequence");

    private final MatchQueryService queryService;
    private final ObjectMapper objectMapper;
    private final Map<String, ClientConnection> clientsBySession = new ConcurrentHashMap<>();
    private final Map<Long, Set<ClientConnection>> clientsByMatch = new ConcurrentHashMap<>();
    private final AtomicInteger connectionCount = new AtomicInteger();
    private final ThreadPoolExecutor senderExecutor = new ThreadPoolExecutor(
            4, 32, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1_000),
            daemonThreads("raw-ball-ws-"), new ThreadPoolExecutor.AbortPolicy());

    public RawBallWebSocketHub(MatchQueryService queryService, ObjectMapper objectMapper) {
        this.queryService = queryService;
        this.objectMapper = objectMapper;
    }

    public void register(WebSocketSession session, long matchId, long since) {
        if (connectionCount.incrementAndGet() > MAX_CONNECTIONS) {
            connectionCount.decrementAndGet();
            closeSession(session, RECONNECT_REQUIRED);
            return;
        }

        ClientConnection connection = new ClientConnection(session, matchId, since);
        clientsBySession.put(session.getId(), connection);
        clientsByMatch.compute(matchId, (ignored, clients) -> {
            Set<ClientConnection> matchClients = clients == null ? ConcurrentHashMap.newKeySet() : clients;
            matchClients.add(connection);
            return matchClients;
        });
        try {
            senderExecutor.execute(() -> replay(connection));
        } catch (java.util.concurrent.RejectedExecutionException exception) {
            logger.warn("Raw WebSocket replay capacity reached for match {}", matchId);
            closeConnection(connection, RECONNECT_REQUIRED);
        }
    }

    public void publish(MatchDeliveryEvent event) {
        RawBallMessage message = RawBallMessage.fromEvent(event);
        var clients = clientsByMatch.get(event.matchId());
        if (clients == null) return;
        for (ClientConnection connection : clients) {
            connection.accept(message);
        }
    }

    public void disconnect(String sessionId) {
        ClientConnection connection = clientsBySession.get(sessionId);
        if (connection != null) closeConnection(connection, CloseStatus.NORMAL);
    }

    @PreDestroy
    public void shutdown() {
        for (ClientConnection connection : new ArrayList<>(clientsBySession.values())) {
            closeConnection(connection, CloseStatus.GOING_AWAY);
        }
        senderExecutor.shutdownNow();
    }

    private void replay(ClientConnection connection) {
        try {
            for (MatchBallReplayResponse ball : queryService
                    .replayBalls(connection.matchId, connection.lastSequence()).balls()) {
                if (!connection.sendReplay(RawBallMessage.fromReplay(connection.matchId, ball))) return;
            }
            connection.finishReplay();
        } catch (IOException | RuntimeException exception) {
            logger.warn("Raw WebSocket replay failed for match {}", connection.matchId, exception);
            closeConnection(connection, CloseStatus.SERVER_ERROR);
        }
    }

    private void drain(ClientConnection connection) {
        try {
            while (true) {
                RawBallMessage next;
                long cursor;
                synchronized (connection.lock) {
                    if (connection.closed) return;
                    connection.pending.headMap(connection.lastSequence, true).clear();
                    if (connection.pending.isEmpty()) {
                        connection.draining = false;
                        return;
                    }
                    var first = connection.pending.firstEntry();
                    if (first.getKey() == connection.lastSequence + 1) {
                        next = connection.pending.pollFirstEntry().getValue();
                        cursor = -1;
                    } else {
                        next = null;
                        cursor = connection.lastSequence;
                    }
                }

                if (next != null) {
                    if (!connection.send(next)) return;
                    continue;
                }

                var missing = queryService.replayBalls(connection.matchId, cursor).balls();
                boolean overflow = false;
                synchronized (connection.lock) {
                    if (connection.closed) return;
                    for (MatchBallReplayResponse ball : missing) {
                        if (ball.seq() > connection.lastSequence) {
                            connection.pending.putIfAbsent(ball.seq(),
                                    RawBallMessage.fromReplay(connection.matchId, ball));
                        }
                    }
                    if (connection.pending.size() > MAX_PENDING_BALLS_PER_CONNECTION) {
                        overflow = true;
                    } else if (connection.pending.isEmpty()
                            || connection.pending.firstKey() > connection.lastSequence + 1) {
                        connection.draining = false;
                        return;
                    }
                }
                if (overflow) {
                    closeConnection(connection, RECONNECT_REQUIRED);
                    return;
                }
            }
        } catch (IOException | RuntimeException exception) {
            logger.warn("Raw WebSocket delivery failed for match {}", connection.matchId, exception);
            closeConnection(connection, CloseStatus.SERVER_ERROR);
        }
    }

    private void scheduleDrain(ClientConnection connection) {
        try {
            senderExecutor.execute(() -> drain(connection));
        } catch (java.util.concurrent.RejectedExecutionException exception) {
            logger.warn("Raw WebSocket delivery capacity reached for match {}", connection.matchId);
            closeConnection(connection, RECONNECT_REQUIRED);
        }
    }

    private void closeConnection(ClientConnection connection, CloseStatus status) {
        if (!connection.markClosed()) return;
        clientsBySession.remove(connection.session.getId(), connection);
        clientsByMatch.computeIfPresent(connection.matchId, (matchId, clients) -> {
            clients.remove(connection);
            return clients.isEmpty() ? null : clients;
        });
        connectionCount.decrementAndGet();
        closeSession(connection.session, status);
    }

    private void closeSession(WebSocketSession session, CloseStatus status) {
        if (!session.isOpen()) return;
        try {
            session.close(status);
        } catch (IOException exception) {
            logger.debug("Unable to close raw WebSocket session {}", session.getId(), exception);
        }
    }

    private static ThreadFactory daemonThreads(String prefix) {
        AtomicInteger number = new AtomicInteger();
        return task -> {
            Thread thread = new Thread(task, prefix + number.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }

    private final class ClientConnection {
        private final WebSocketSession session;
        private final long matchId;
        private final Object lock = new Object();
        private final TreeMap<Long, RawBallMessage> pending = new TreeMap<>();
        private long lastSequence;
        private boolean replaying = true;
        private boolean draining;
        private boolean closed;

        private ClientConnection(WebSocketSession session, long matchId, long since) {
            this.session = session;
            this.matchId = matchId;
            this.lastSequence = since;
        }

        private long lastSequence() {
            synchronized (lock) {
                return lastSequence;
            }
        }

        private boolean sendReplay(RawBallMessage message) throws IOException {
            synchronized (lock) {
                if (closed) return false;
                if (message.seq() <= lastSequence) return true;
            }
            sendMessage(message);
            synchronized (lock) {
                if (message.seq() > lastSequence) lastSequence = message.seq();
                return !closed;
            }
        }

        private void finishReplay() {
            boolean overflow;
            synchronized (lock) {
                if (closed) return;
                replaying = false;
                pending.headMap(lastSequence, true).clear();
                overflow = pending.size() > MAX_PENDING_BALLS_PER_CONNECTION;
                if (!overflow) scheduleDrainLocked();
            }
            if (overflow) closeConnection(this, RECONNECT_REQUIRED);
        }

        private void accept(RawBallMessage message) {
            boolean overflow = false;
            synchronized (lock) {
                if (closed || message.seq() <= lastSequence) return;
                pending.putIfAbsent(message.seq(), message);
                if (pending.size() > MAX_PENDING_BALLS_PER_CONNECTION) {
                    overflow = true;
                } else if (!replaying) {
                    scheduleDrainLocked();
                }
            }
            if (overflow) closeConnection(this, RECONNECT_REQUIRED);
        }

        private boolean send(RawBallMessage message) throws IOException {
            if (!sendReplay(message)) return false;
            return true;
        }

        private void sendMessage(RawBallMessage message) throws IOException {
            if (!session.isOpen()) {
                closeConnection(this, CloseStatus.NORMAL);
                return;
            }
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
        }

        private void scheduleDrainLocked() {
            if (replaying || draining || pending.isEmpty() || closed) return;
            draining = true;
            scheduleDrain(this);
        }

        private boolean markClosed() {
            synchronized (lock) {
                if (closed) return false;
                closed = true;
                pending.clear();
                return true;
            }
        }
    }
}
