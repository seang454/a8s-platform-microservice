package co.istad.cluster.application.agent;

import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.domain.enums.ClusterStatus;
import co.istad.cluster.service.ClusterApplicationServiceImpl;
import co.istad.cluster.service.dto.ClusterCompatibilityReport;
import co.istad.cluster.service.dto.ClusterPreflightReport;
import co.istad.cluster.service.port.input.GetClusterUseCase;
import co.istad.cluster.service.port.output.ClusterBootstrapPort;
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
public class AgentWebSocketHandler extends TextWebSocketHandler {

    private static final String ATTR_CLUSTER_ID = "clusterId";

    private final GetClusterUseCase getClusterUseCase;
    private final ClusterApplicationServiceImpl clusterApplicationService;
    private final ClusterBootstrapPort clusterBootstrapPort;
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
            case "K8S_API_RESPONSE" -> {
                String requestId = String.valueOf(msg.getOrDefault("requestId", ""));
                int statusCode = Integer.parseInt(String.valueOf(msg.getOrDefault("statusCode", "500")));
                String body = String.valueOf(msg.getOrDefault("body", "{}"));
                sessionRegistry.resolveApiResponse(requestId, statusCode, body);
            }
            case "HELM_COMMAND_RESULT" -> {
                String requestId = String.valueOf(msg.getOrDefault("requestId", ""));
                boolean success = Boolean.parseBoolean(String.valueOf(msg.getOrDefault("success", "false")));
                String output = String.valueOf(msg.getOrDefault("output", ""));
                sessionRegistry.resolveHelmCommandResult(requestId, success, output);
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
        UUID clusterId = cluster.getId();
        clusterApplicationService.markAgentClusterBootstrapping(clusterId, cluster.getApiServerEndpoint());
        sessionRegistry.appendLog(clusterId, "Starting full Fabric8 bootstrap pipeline over agent WebSocket proxy...");

        Thread.startVirtualThread(() -> {
            try {
                sessionRegistry.appendLog(clusterId, "[1/3] Running preflight sizing analysis...");
                ClusterPreflightReport preflight = clusterBootstrapPort.runPreflightSizing(cluster);
                sessionRegistry.appendLog(clusterId, "Preflight: " + preflight.summary());

                sessionRegistry.appendLog(clusterId, "[2/3] Inspecting cluster compatibility...");
                ClusterCompatibilityReport compat = clusterBootstrapPort.inspectCompatibility(cluster);
                if (compat.components() != null) {
                    compat.components().forEach(c ->
                            sessionRegistry.appendLog(clusterId, "  - " + c.componentName() + ": " + c.state() + " (" + c.message() + ")")
                    );
                }

                if (!compat.canProceed()) {
                    sessionRegistry.appendLog(clusterId, "FAILED: " + compat.recommendation());
                    clusterApplicationService.completeAgentBootstrap(clusterId, false);
                    return;
                }

                sessionRegistry.appendLog(clusterId, "[3/3] Executing idempotent bootstrap (namespaces, identity, storage, telemetry shippers)...");
                boolean success = clusterBootstrapPort.executeIdempotentBootstrap(cluster, compat);
                sessionRegistry.appendLog(
                        clusterId,
                        success
                                ? "SUCCESS: Full cluster bootstrap completed and ready."
                                : "FAILED: Bootstrap encountered errors. Check a8s-cluster logs."
                );
                if (success && cluster.getStorageProvider() == co.istad.cluster.domain.enums.StorageProvider.LONGHORN
                        && cluster.getDefaultIngressDomain() != null && !cluster.getDefaultIngressDomain().isBlank()) {
                    sessionRegistry.appendLog(clusterId, "Longhorn UI URL: http://longhorn." + cluster.getDefaultIngressDomain());
                }
                clusterApplicationService.completeAgentBootstrap(clusterId, success);
            } catch (Exception ex) {
                log.error("Full agent-proxy bootstrap failed for cluster {}: {}", clusterId, ex.getMessage(), ex);
                sessionRegistry.appendLog(clusterId, "FAILED: " + ex.getMessage());
                clusterApplicationService.completeAgentBootstrap(clusterId, false);
            }
        });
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
