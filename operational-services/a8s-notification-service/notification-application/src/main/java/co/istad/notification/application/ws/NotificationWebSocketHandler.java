package co.istad.notification.application.ws;

import co.istad.notification.domain.aggregate.NotificationAggregate;
import co.istad.notification.service.port.output.NotificationWebSocketPort;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * WebSocket handler for real-time user notifications at /ws/notifications?token=<jwt>.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationWebSocketHandler extends TextWebSocketHandler implements NotificationWebSocketPort {

    private static final String ATTR_USER_ID = "userId";

    private final ObjectProvider<JwtDecoder> jwtDecoderProvider;
    private final ObjectMapper objectMapper;
    private final Map<String, CopyOnWriteArrayList<WebSocketSession>> sessionsByUser = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String token = extractToken(session.getUri());
        if (token == null || token.isBlank()) {
            log.warn("Closing notification WebSocket {}: missing token query parameter", session.getId());
            session.close(CloseStatus.NOT_ACCEPTABLE.withReason("Missing token"));
            return;
        }

        JwtDecoder decoder = jwtDecoderProvider.getIfAvailable();
        if (decoder == null) {
            log.warn("Closing notification WebSocket {}: JwtDecoder bean unavailable", session.getId());
            session.close(CloseStatus.SERVER_ERROR.withReason("Auth decoder unavailable"));
            return;
        }

        try {
            Jwt jwt = decoder.decode(token);
            String userId = jwt.getSubject();
            if (userId == null || userId.isBlank()) {
                session.close(CloseStatus.NOT_ACCEPTABLE.withReason("Missing subject"));
                return;
            }
            session.getAttributes().put(ATTR_USER_ID, userId);
            sessionsByUser.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).add(session);

            // Also register under "uuid" claim and deterministic UUID if subject is not a raw UUID
            String uuidClaim = jwt.getClaimAsString("uuid");
            if (uuidClaim != null && !uuidClaim.isBlank() && !uuidClaim.equals(userId)) {
                sessionsByUser.computeIfAbsent(uuidClaim, k -> new CopyOnWriteArrayList<>()).add(session);
            }
            try {
                UUID.fromString(userId);
            } catch (IllegalArgumentException e) {
                // userId is a username (e.g. "seang"), also map deterministic UUID string
                String derivedUuid = UUID.nameUUIDFromBytes(userId.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
                sessionsByUser.computeIfAbsent(derivedUuid, k -> new CopyOnWriteArrayList<>()).add(session);
            }

            log.debug("Notification WebSocket connected: session={} userId={}", session.getId(), userId);
        } catch (Exception ex) {
            log.warn("Closing notification WebSocket {}: invalid JWT ({})", session.getId(), ex.getMessage());
            session.close(CloseStatus.NOT_ACCEPTABLE.withReason("Invalid token"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Object userId = session.getAttributes().get(ATTR_USER_ID);
        if (userId instanceof String key) {
            List<WebSocketSession> list = sessionsByUser.get(key);
            if (list != null) {
                list.remove(session);
                if (list.isEmpty()) {
                    sessionsByUser.remove(key, list);
                }
            }
        }
    }

    @Override
    public void pushToUser(UUID userUuid, NotificationAggregate notification) {
        if (userUuid == null || notification == null) {
            return;
        }
        List<WebSocketSession> sessions = sessionsByUser.get(userUuid.toString());
        if (sessions == null || sessions.isEmpty()) {
            return;
        }

        String json;
        try {
            json = objectMapper.writeValueAsString(buildPayload(notification));
        } catch (Exception ex) {
            log.warn("Failed to serialize notification {} for WebSocket push: {}", notification.getId(), ex.getMessage());
            return;
        }

        TextMessage message = new TextMessage(json);
        for (WebSocketSession session : sessions) {
            if (!session.isOpen()) {
                continue;
            }
            try {
                synchronized (session) {
                    session.sendMessage(message);
                }
            } catch (IOException ex) {
                log.debug("Failed to push notification to WebSocket session {}: {}", session.getId(), ex.getMessage());
            }
        }
    }

    private Map<String, Object> buildPayload(NotificationAggregate n) {
        Map<String, Object> data = new HashMap<>();
        if (n.getDataJson() != null && !n.getDataJson().isBlank()) {
            try {
                data.putAll(objectMapper.readValue(n.getDataJson(), new TypeReference<>() {}));
            } catch (Exception ignored) {
            }
        }
        data.putIfAbsent("tone", n.getTone() != null ? n.getTone().name().toLowerCase() : "info");

        Map<String, Object> payload = new HashMap<>();
        payload.put("id", n.getId() != null ? n.getId().toString() : null);
        payload.put("type", n.getType() != null ? n.getType().name() : "SYSTEM");
        payload.put("title", n.getTitle());
        payload.put("message", n.getBody() != null ? n.getBody() : "");
        payload.put("data", data);
        return payload;
    }

    private static String extractToken(URI uri) {
        if (uri == null) {
            return null;
        }
        return UriComponentsBuilder.fromUri(uri).build().getQueryParams().getFirst("token");
    }
}
