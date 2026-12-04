package co.istad.agent.ws;

import co.istad.agent.config.AgentConfigProperties;
import co.istad.agent.service.AgentCommandExecutor;
import co.istad.agent.service.InClusterBootstrapExecutor;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicReference;

@Component
@RequiredArgsConstructor
@Slf4j
public class AgentWebSocketRunner implements WebSocket.Listener {

    private final AgentConfigProperties properties;
    private final InClusterBootstrapExecutor bootstrapExecutor;
    private final AgentCommandExecutor commandExecutor;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final AtomicReference<WebSocket> activeSocket = new AtomicReference<>();
    private final StringBuilder textBuffer = new StringBuilder();

    @PostConstruct
    public void init() {
        connectIfDisconnected();
    }

    @Scheduled(fixedDelay = 5000)
    public void reconnectLoop() {
        connectIfDisconnected();
    }

    @Scheduled(fixedDelay = 20000)
    public void heartbeat() {
        WebSocket ws = activeSocket.get();
        if (ws != null && !ws.isOutputClosed()) {
            sendJson(ws, Map.of("type", "PING"));
        }
    }

    private void connectIfDisconnected() {
        if (properties.getGrpcTarget() != null && !properties.getGrpcTarget().isBlank()) {
            return; // gRPC bidirectional tunnel is primary when A8S_GRPC_TARGET is configured
        }
        WebSocket current = activeSocket.get();
        if (current != null && !current.isOutputClosed()) {
            return;
        }
        if (properties.getToken() == null || properties.getToken().isBlank()) {
            log.warn("A8S_AGENT_TOKEN is not set. Waiting for configuration...");
            return;
        }

        try {
            log.info("Connecting outbound to A8S platform at {}...", properties.getWsUrl());
            WebSocket ws = httpClient.newWebSocketBuilder()
                    .header("Authorization", "Bearer " + properties.getToken())
                    .connectTimeout(Duration.ofSeconds(10))
                    .buildAsync(URI.create(properties.getWsUrl()), this)
                    .join();
            activeSocket.set(ws);
        } catch (Exception ex) {
            log.warn("Failed to connect to {}: {}. Retrying in 5s...", properties.getWsUrl(), ex.getMessage());
        }
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        log.info("Outbound WebSocket tunnel established to {}", properties.getWsUrl());
        textBuffer.setLength(0);
        webSocket.request(1);
        String k8sVersion = bootstrapExecutor.detectKubernetesVersion();
        sendJson(webSocket, Map.of(
                "type", "AGENT_HELLO",
                "k8sVersion", k8sVersion,
                "apiServerEndpoint", "https://kubernetes.default.svc",
                "proxyEnabled", true
        ));
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        textBuffer.append(data);
        if (last) {
            String payload = textBuffer.toString();
            textBuffer.setLength(0);
            handleMessage(webSocket, payload);
        }
        webSocket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        log.warn("WebSocket closed ({}): {}", statusCode, reason);
        textBuffer.setLength(0);
        activeSocket.compareAndSet(webSocket, null);
        return null;
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        log.error("WebSocket error: {}", error.getMessage());
        textBuffer.setLength(0);
        activeSocket.compareAndSet(webSocket, null);
    }

    private void handleMessage(WebSocket ws, String payload) {
        try {
            Map<String, Object> msg = objectMapper.readValue(payload, new TypeReference<>() {});
            String type = String.valueOf(msg.getOrDefault("type", ""));

            if ("BOOTSTRAP_COMMAND".equals(type)) {
                Thread.startVirtualThread(() -> {
                    boolean success = bootstrapExecutor.executeBootstrap(msg, line ->
                            sendJson(ws, Map.of("type", "BOOTSTRAP_LOG", "message", line))
                    );
                    sendJson(ws, Map.of(
                            "type", "BOOTSTRAP_RESULT",
                            "success", success,
                            "message", success ? "Cluster bootstrapped and ready." : "Bootstrap encountered errors."
                    ));
                });
            } else if ("TEARDOWN_COMMAND".equals(type)) {
                Thread.startVirtualThread(() -> {
                    boolean success = bootstrapExecutor.executeTeardown(line ->
                            log.info("[TEARDOWN] {}", line)
                    );
                    sendJson(ws, Map.of(
                            "type", "TEARDOWN_RESULT",
                            "success", success
                    ));
                });
            } else if ("K8S_API_REQUEST".equals(type)) {
                Thread.startVirtualThread(() -> handleK8sApiRequest(ws, msg));
            } else if ("HELM_COMMAND".equals(type)) {
                Thread.startVirtualThread(() -> handleHelmCommand(ws, msg));
            }
        } catch (Exception ex) {
            log.error("Failed to process platform message: {}", ex.getMessage());
        }
    }

    private void sendJson(WebSocket ws, Map<String, Object> payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            synchronized (ws) {
                ws.sendText(json, true).join();
            }
        } catch (Exception ex) {
            log.warn("Failed to send message over WebSocket: {}", ex.getMessage());
        }
    }

    /**
     * Handles a K8S_API_REQUEST from a8s-cluster:
     * Forwards the HTTP request to the in-cluster kube-apiserver and sends back K8S_API_RESPONSE.
     */
    private void handleK8sApiRequest(WebSocket ws, Map<String, Object> msg) {
        String requestId = String.valueOf(msg.getOrDefault("requestId", ""));
        String method = String.valueOf(msg.getOrDefault("method", "GET"));
        String path = String.valueOf(msg.getOrDefault("path", "/api/v1"));
        String contentType = String.valueOf(msg.getOrDefault("contentType", "application/json"));
        String body = msg.containsKey("body") ? String.valueOf(msg.get("body")) : null;

        var res = commandExecutor.executeK8sApiRequest(method, path, body, contentType);
        Map<String, Object> reply = new HashMap<>();
        reply.put("type", "K8S_API_RESPONSE");
        reply.put("requestId", requestId);
        reply.put("statusCode", res.statusCode());
        reply.put("body", res.body());
        sendJson(ws, reply);
    }

    private void handleHelmCommand(WebSocket ws, Map<String, Object> msg) {
        String requestId = String.valueOf(msg.getOrDefault("requestId", ""));
        String action = String.valueOf(msg.getOrDefault("action", "INSTALL"));
        String releaseName = String.valueOf(msg.getOrDefault("releaseName", ""));
        String namespace = String.valueOf(msg.getOrDefault("namespace", "default"));
        String repoName = msg.get("repoName") != null ? String.valueOf(msg.get("repoName")) : "";
        String repoUrl = msg.get("repoUrl") != null ? String.valueOf(msg.get("repoUrl")) : "";
        String chart = msg.get("chart") != null ? String.valueOf(msg.get("chart")) : "";
        String version = msg.get("version") != null ? String.valueOf(msg.get("version")) : "";
        String timeout = msg.get("timeout") != null ? String.valueOf(msg.get("timeout")) : "10m";

        var res = commandExecutor.executeHelmCommand(
                action, releaseName, namespace, repoName, repoUrl, chart, version, timeout
        );
        sendJson(ws, Map.of(
                "type", "HELM_COMMAND_RESULT",
                "requestId", requestId,
                "success", res.success(),
                "output", res.output()
        ));
    }
}
