package co.istad.cluster.application.agent;

import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.domain.enums.ClusterStatus;
import co.istad.cluster.service.ClusterApplicationServiceImpl;
import co.istad.cluster.service.port.input.GetClusterUseCase;
import co.istad.cluster.service.port.output.ClusterAgentPort;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class AgentWebSocketHandler extends TextWebSocketHandler implements ClusterAgentPort {

    private static final String ATTR_CLUSTER_ID = "clusterId";

    private final GetClusterUseCase getClusterUseCase;
    private final ClusterApplicationServiceImpl clusterApplicationService;
    private final AgentSessionRegistry sessionRegistry;
    private final ObjectMapper objectMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String token = extractToken(session);
        if (token == null || token.isBlank()) {
            log.warn("Rejected agent WebSocket connection {}: missing token", session.getId());
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Missing agent token"));
            return;
        }

        Optional<ClusterAggregate> clusterOpt = getClusterUseCase.getClusterByAgentToken(token);
        if (clusterOpt.isEmpty()) {
            log.warn("Rejected agent WebSocket connection {}: invalid token", session.getId());
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Invalid agent token"));
            return;
        }

        ClusterAggregate cluster = clusterOpt.get();
        session.getAttributes().put(ATTR_CLUSTER_ID, cluster.getId());
        sessionRegistry.registerSession(cluster.getId(), session);

        log.info("Agent WebSocket authenticated for cluster '{}' ({})", cluster.getName(), cluster.getId());

        if (cluster.getStatus() == ClusterStatus.PENDING || cluster.getStatus() == ClusterStatus.DISCONNECTED) {
            clusterApplicationService.markAgentClusterConnected(cluster.getId(), cluster.getApiServerEndpoint());
            sessionRegistry.appendLog(cluster.getId(), "Agent connected! Waiting for you to click 'Start Bootstrap'.");
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        UUID clusterId = (UUID) session.getAttributes().get(ATTR_CLUSTER_ID);
        if (clusterId == null) {
            return;
        }

        Map<String, Object> msg = objectMapper.readValue(message.getPayload(), new TypeReference<>() {});
        String type = String.valueOf(msg.getOrDefault("type", ""));

        switch (type) {
            case "AGENT_HELLO" -> {
                String k8sVersion = String.valueOf(msg.getOrDefault("k8sVersion", "unknown"));
                String apiEndpoint = String.valueOf(msg.getOrDefault("apiServerEndpoint", "https://kubernetes.default.svc"));
                clusterApplicationService.markAgentClusterConnected(clusterId, apiEndpoint);
                sessionRegistry.appendLog(clusterId, "Handshake OK (Kubernetes " + k8sVersion + "). Ready for bootstrap.");
            }
            case "BOOTSTRAP_LOG" -> {
                String logLine = String.valueOf(msg.getOrDefault("message", ""));
                sessionRegistry.appendLog(clusterId, logLine);
            }
            case "BOOTSTRAP_RESULT" -> {
                boolean success = Boolean.parseBoolean(String.valueOf(msg.getOrDefault("success", "false")));
                String summary = String.valueOf(msg.getOrDefault("message", ""));
                sessionRegistry.appendLog(clusterId, (success ? "SUCCESS: " : "FAILED: ") + summary);
                clusterApplicationService.completeAgentBootstrap(clusterId, success);
            }
            case "PING" -> {
                sessionRegistry.sendMessage(clusterId, Map.of("type", "PONG"));
            }
            default -> log.debug("Unhandled agent message type '{}' from cluster {}", type, clusterId);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        UUID clusterId = (UUID) session.getAttributes().get(ATTR_CLUSTER_ID);
        if (clusterId != null) {
            sessionRegistry.removeSession(clusterId, session);
            sessionRegistry.appendLog(clusterId, "Agent disconnected (" + status.getCode() + ")");
            log.info("Agent WebSocket disconnected for cluster {}: {}", clusterId, status);
        }
    }

    @Override
    public boolean dispatchTeardown(UUID clusterId) {
        if (!sessionRegistry.isConnected(clusterId)) {
            return false;
        }
        sessionRegistry.appendLog(clusterId, "Dispatching teardown command to remove bootstrapped resources...");
        return sessionRegistry.sendMessage(clusterId, Map.of(
                "type", "TEARDOWN_COMMAND",
                "clusterId", clusterId.toString()
        ));
    }

    public boolean triggerBootstrap(UUID clusterId) {
        if (!sessionRegistry.isConnected(clusterId)) {
            return false;
        }
        ClusterAggregate cluster = getClusterUseCase.getClusterById(clusterId)
                .orElseThrow(() -> new IllegalArgumentException("Cluster not found: " + clusterId));
        triggerBootstrap(cluster);
        return true;
    }

    private void triggerBootstrap(ClusterAggregate cluster) {
        clusterApplicationService.markAgentClusterBootstrapping(cluster.getId(), cluster.getApiServerEndpoint());
        sessionRegistry.appendLog(cluster.getId(), "Dispatching automated bootstrap pipeline to a8s-agent...");

        Map<String, Object> cmd = new LinkedHashMap<>();
        cmd.put("type", "BOOTSTRAP_COMMAND");
        cmd.put("clusterId", cluster.getId().toString());
        cmd.put("clusterName", cluster.getName());
        cmd.put("workspaceId", cluster.getWorkspaceId() != null ? cluster.getWorkspaceId().toString() : "");
        cmd.put("environment", cluster.getEnvironment() != null ? cluster.getEnvironment().name() : "PRODUCTION");
        cmd.put("provider", cluster.getProvider() != null ? cluster.getProvider().name() : "BYOK");
        cmd.put("defaultIngressDomain", cluster.getDefaultIngressDomain() != null ? cluster.getDefaultIngressDomain() : "seang.shop");

        sessionRegistry.sendMessage(cluster.getId(), cmd);
    }

    private String extractToken(WebSocketSession session) {
        String authHeader = session.getHandshakeHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        URI uri = session.getUri();
        if (uri != null && uri.getQuery() != null) {
            for (String param : uri.getQuery().split("&")) {
                if (param.startsWith("token=")) {
                    return param.substring("token=".length()).trim();
                }
            }
        }
        return null;
    }
}
