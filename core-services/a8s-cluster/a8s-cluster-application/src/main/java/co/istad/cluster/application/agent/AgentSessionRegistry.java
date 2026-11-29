package co.istad.cluster.application.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
@RequiredArgsConstructor
@Slf4j
public class AgentSessionRegistry {

    private static final int MAX_LOG_LINES = 100;

    private final ObjectMapper objectMapper;
    private final Map<UUID, WebSocketSession> activeSessions = new ConcurrentHashMap<>();
    private final Map<UUID, List<String>> clusterLogs = new ConcurrentHashMap<>();

    public void registerSession(UUID clusterId, WebSocketSession session) {
        activeSessions.put(clusterId, session);
        appendLog(clusterId, "Agent connected from remote cluster (session " + session.getId() + ")");
    }

    public void removeSession(UUID clusterId, WebSocketSession session) {
        activeSessions.computeIfPresent(clusterId, (id, existing) ->
                existing.getId().equals(session.getId()) ? null : existing);
    }

    public boolean isConnected(UUID clusterId) {
        WebSocketSession session = activeSessions.get(clusterId);
        return session != null && session.isOpen();
    }

    public void appendLog(UUID clusterId, String message) {
        List<String> logs = clusterLogs.computeIfAbsent(clusterId, k -> new CopyOnWriteArrayList<>());
        String line = "[" + Instant.now().toString() + "] " + message;
        logs.add(line);
        while (logs.size() > MAX_LOG_LINES) {
            logs.remove(0);
        }
    }

    public List<String> getLogs(UUID clusterId) {
        List<String> logs = clusterLogs.get(clusterId);
        if (logs == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(logs);
    }

    public boolean sendMessage(UUID clusterId, Map<String, Object> payload) {
        WebSocketSession session = activeSessions.get(clusterId);
        if (session == null || !session.isOpen()) {
            log.warn("Cannot send message to cluster {}: no active WebSocket session", clusterId);
            return false;
        }
        try {
            String json = objectMapper.writeValueAsString(payload);
            synchronized (session) {
                session.sendMessage(new TextMessage(json));
            }
            return true;
        } catch (IOException ex) {
            log.error("Failed to send WebSocket message to cluster {}: {}", clusterId, ex.getMessage());
            return false;
        }
    }
}
