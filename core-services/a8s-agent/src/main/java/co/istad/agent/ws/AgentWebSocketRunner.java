package co.istad.agent.ws;

import co.istad.agent.config.AgentConfigProperties;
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
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicReference;

@Component
@RequiredArgsConstructor
@Slf4j
public class AgentWebSocketRunner implements WebSocket.Listener {

    private final AgentConfigProperties properties;
    private final InClusterBootstrapExecutor bootstrapExecutor;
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
        webSocket.request(1);
        String k8sVersion = bootstrapExecutor.detectKubernetesVersion();
        sendJson(webSocket, Map.of(
                "type", "AGENT_HELLO",
                "k8sVersion", k8sVersion,
                "apiServerEndpoint", "https://kubernetes.default.svc"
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
        activeSocket.compareAndSet(webSocket, null);
        return null;
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        log.error("WebSocket error: {}", error.getMessage());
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
            }
        } catch (Exception ex) {
            log.error("Failed to process platform message: {}", ex.getMessage());
        }
    }

    private void sendJson(WebSocket ws, Map<String, Object> payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            ws.sendText(json, true);
        } catch (Exception ex) {
            log.warn("Failed to send message over WebSocket: {}", ex.getMessage());
        }
    }
}
