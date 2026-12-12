package co.istad.cluster.application.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Browser-facing WebSocket for interactive pod exec.
 * Protocol:
 *  - client -> server (text JSON): {"type":"input","data":"..."} | {"type":"resize","cols":N,"rows":N}
 *  - server -> client: binary frames = raw terminal output; text JSON {"type":"closed","error":"..."} on end.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class K8sExecWebSocketHandler extends AbstractWebSocketHandler {

    private static final int MAX_SESSIONS_PER_CLUSTER = 10;
    private static final String ATTR_CLUSTER = "execClusterId";
    private static final String ATTR_EXEC_ID = "execSessionId";

    private static final org.slf4j.Logger AUDIT = org.slf4j.LoggerFactory.getLogger("k8s-audit");

    private final ExecTicketService ticketService;
    private final AgentSessionRegistry registry;
    private final ObjectMapper objectMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String ticketValue = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams().getFirst("ticket");
        Optional<ExecTicketService.ExecTicket> ticketOpt = ticketService.consume(ticketValue);
        if (ticketOpt.isEmpty()) {
            sendClosed(session, "Invalid or expired exec ticket.");
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        ExecTicketService.ExecTicket ticket = ticketOpt.get();
        UUID clusterId = ticket.clusterId();

        if (!registry.isConnected(clusterId)) {
            sendClosed(session, "a8s-agent is not connected.");
            session.close(CloseStatus.NORMAL);
            return;
        }
        if (!registry.supportsExec(clusterId)) {
            sendClosed(session, "This agent does not support exec yet. Upgrade a8s-agent and make sure it connects over gRPC.");
            session.close(CloseStatus.NORMAL);
            return;
        }
        if (registry.execSessionCount(clusterId) >= MAX_SESSIONS_PER_CLUSTER) {
            sendClosed(session, "Too many open exec sessions for this cluster.");
            session.close(CloseStatus.NORMAL);
            return;
        }

        String execId = UUID.randomUUID().toString();
        session.getAttributes().put(ATTR_CLUSTER, clusterId);
        session.getAttributes().put(ATTR_EXEC_ID, execId);

        boolean opened = registry.openExec(clusterId, execId, ticket.namespace(), ticket.pod(), ticket.container(),
                List.of(), new AgentSessionRegistry.ExecListener() {
                    @Override
                    public void onOutput(byte[] data) {
                        sendBinary(session, data);
                    }

                    @Override
                    public void onClosed(String error) {
                        sendClosed(session, error);
                        try {
                            session.close(CloseStatus.NORMAL);
                        } catch (IOException ignored) {
                        }
                    }
                });
        AUDIT.info("actor={} cluster={} action=exec-open namespace={} pod={} container={} success={}",
                ticket.user(), clusterId, ticket.namespace(), ticket.pod(), ticket.container(), opened);
        if (!opened) {
            sendClosed(session, "Could not open exec session through the agent tunnel.");
            session.close(CloseStatus.NORMAL);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        UUID clusterId = (UUID) session.getAttributes().get(ATTR_CLUSTER);
        String execId = (String) session.getAttributes().get(ATTR_EXEC_ID);
        if (clusterId == null || execId == null) return;

        JsonNode node = objectMapper.readTree(message.getPayload());
        String type = node.path("type").asText("");
        switch (type) {
            case "input" -> registry.sendExecInput(clusterId, execId,
                    node.path("data").asText("").getBytes(StandardCharsets.UTF_8));
            case "resize" -> registry.resizeExec(clusterId, execId,
                    node.path("cols").asInt(80), node.path("rows").asInt(24));
            default -> { }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        UUID clusterId = (UUID) session.getAttributes().get(ATTR_CLUSTER);
        String execId = (String) session.getAttributes().get(ATTR_EXEC_ID);
        if (clusterId != null && execId != null) {
            registry.closeExec(clusterId, execId);
        }
    }

    private void sendBinary(WebSocketSession session, byte[] data) {
        try {
            synchronized (session) {
                if (session.isOpen()) session.sendMessage(new BinaryMessage(data));
            }
        } catch (IOException ex) {
            log.debug("Failed to send exec output: {}", ex.getMessage());
        }
    }

    private void sendClosed(WebSocketSession session, String error) {
        try {
            String json = objectMapper.writeValueAsString(
                    java.util.Map.of("type", "closed", "error", error == null ? "" : error));
            synchronized (session) {
                if (session.isOpen()) session.sendMessage(new TextMessage(json));
            }
        } catch (IOException ex) {
            log.debug("Failed to send exec close notice: {}", ex.getMessage());
        }
    }
}
