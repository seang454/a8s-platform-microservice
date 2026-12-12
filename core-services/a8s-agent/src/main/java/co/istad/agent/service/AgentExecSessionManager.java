package co.istad.agent.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Bridges interactive "kubectl exec"-style sessions between the a8s-cluster gRPC tunnel
 * and the in-cluster kube-apiserver using the Kubernetes WebSocket exec protocol
 * (sub-protocol v4.channel.k8s.io).
 *
 * Channel bytes: 0=stdin, 1=stdout, 2=stderr, 3=error/status, 4=terminal resize.
 */
@Component
@Slf4j
public class AgentExecSessionManager {

    private static final String SUBPROTOCOL = "v4.channel.k8s.io";
    private static final long IDLE_TIMEOUT_MILLIS = TimeUnit.MINUTES.toMillis(10);

    /** Sink used to send output frames back through the tunnel. */
    public interface OutputSink {
        void emit(String sessionId, byte[] data, boolean closed, String error);
    }

    private final AgentCommandExecutor executor;
    private final Map<String, ExecSession> sessions = new ConcurrentHashMap<>();
    private final ScheduledExecutorService reaper = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "exec-session-reaper");
        t.setDaemon(true);
        return t;
    });

    public AgentExecSessionManager(AgentCommandExecutor executor) {
        this.executor = executor;
        reaper.scheduleWithFixedDelay(this::reapIdleSessions, 30, 30, TimeUnit.SECONDS);
    }

    private static final class ExecSession {
        final String id;
        final OutputSink sink;
        volatile WebSocket socket;
        volatile long lastActivity = System.currentTimeMillis();
        volatile boolean closed;
        private CompletableFuture<?> sendChain = CompletableFuture.completedFuture(null);

        ExecSession(String id, OutputSink sink) {
            this.id = id;
            this.sink = sink;
        }

        synchronized void send(byte channel, byte[] payload) {
            WebSocket ws = socket;
            if (ws == null || closed) return;
            ByteBuffer buf = ByteBuffer.allocate(payload.length + 1);
            buf.put(channel).put(payload).flip();
            sendChain = sendChain.handle((v, t) -> null).thenCompose(v -> ws.sendBinary(buf, true));
        }
    }

    public void open(String sessionId, String namespace, String pod, String container,
                     List<String> command, boolean tty, OutputSink sink) {
        ExecSession session = new ExecSession(sessionId, sink);
        sessions.put(sessionId, session);

        try {
            StringBuilder uri = new StringBuilder("wss://kubernetes.default.svc/api/v1/namespaces/")
                    .append(enc(namespace)).append("/pods/").append(enc(pod)).append("/exec?stdin=true&stdout=true&stderr=")
                    .append(!tty).append("&tty=").append(tty);
            if (container != null && !container.isBlank()) {
                uri.append("&container=").append(enc(container));
            }
            List<String> cmd = (command == null || command.isEmpty())
                    ? List.of("/bin/sh", "-c", "command -v bash >/dev/null 2>&1 && exec bash || exec sh")
                    : command;
            for (String part : cmd) {
                uri.append("&command=").append(enc(part));
            }

            HttpClient client = executor.httpClient();
            client.newWebSocketBuilder()
                    .subprotocols(SUBPROTOCOL)
                    .header("Authorization", "Bearer " + executor.serviceAccountToken())
                    .connectTimeout(Duration.ofSeconds(15))
                    .buildAsync(URI.create(uri.toString()), new Listener(session))
                    .whenComplete((ws, err) -> {
                        if (err != null) {
                            log.warn("Exec session {} failed to open: {}", sessionId, err.getMessage());
                            finish(session, "Failed to open exec stream: " + rootMessage(err));
                        } else {
                            session.socket = ws;
                        }
                    });
        } catch (Exception ex) {
            log.warn("Exec session {} setup error: {}", sessionId, ex.getMessage());
            finish(session, "Failed to open exec stream: " + ex.getMessage());
        }
    }

    public void input(String sessionId, byte[] data) {
        ExecSession s = sessions.get(sessionId);
        if (s == null) return;
        s.lastActivity = System.currentTimeMillis();
        s.send((byte) 0, data);
    }

    public void resize(String sessionId, int cols, int rows) {
        ExecSession s = sessions.get(sessionId);
        if (s == null || cols <= 0 || rows <= 0) return;
        String json = "{\"Width\":" + cols + ",\"Height\":" + rows + "}";
        s.send((byte) 4, json.getBytes(StandardCharsets.UTF_8));
    }

    public void close(String sessionId) {
        ExecSession s = sessions.remove(sessionId);
        if (s == null) return;
        s.closed = true;
        WebSocket ws = s.socket;
        if (ws != null) {
            try {
                ws.sendClose(WebSocket.NORMAL_CLOSURE, "closed").exceptionally(t -> null);
            } catch (Exception ignored) {
                ws.abort();
            }
        }
    }

    public void closeAll() {
        for (String id : List.copyOf(sessions.keySet())) {
            close(id);
        }
    }

    private void finish(ExecSession session, String error) {
        if (sessions.remove(session.id) == null && session.closed) return;
        session.closed = true;
        session.sink.emit(session.id, new byte[0], true, error);
    }

    private void reapIdleSessions() {
        long now = System.currentTimeMillis();
        for (ExecSession s : sessions.values()) {
            if (now - s.lastActivity > IDLE_TIMEOUT_MILLIS) {
                log.info("Closing idle exec session {}", s.id);
                finish(s, "Session closed after 10 minutes of inactivity.");
                WebSocket ws = s.socket;
                if (ws != null) ws.abort();
            }
        }
    }

    private static String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String rootMessage(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null) cur = cur.getCause();
        return cur.getMessage() != null ? cur.getMessage() : cur.getClass().getSimpleName();
    }

    private final class Listener implements WebSocket.Listener {
        private final ExecSession session;
        private final ByteArrayOutputStream fragments = new ByteArrayOutputStream();

        Listener(ExecSession session) {
            this.session = session;
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            session.socket = webSocket;
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
            byte[] chunk = new byte[data.remaining()];
            data.get(chunk);
            fragments.write(chunk, 0, chunk.length);
            if (last) {
                byte[] frame = fragments.toByteArray();
                fragments.reset();
                handleFrame(frame);
            }
            webSocket.request(1);
            return null;
        }

        private void handleFrame(byte[] frame) {
            if (frame.length == 0) return;
            session.lastActivity = System.currentTimeMillis();
            byte channel = frame[0];
            byte[] payload = new byte[frame.length - 1];
            System.arraycopy(frame, 1, payload, 0, payload.length);
            switch (channel) {
                case 1, 2 -> {
                    if (payload.length > 0) session.sink.emit(session.id, payload, false, "");
                }
                case 3 -> {
                    // Status frame; non-empty on completion/error.
                    String status = new String(payload, StandardCharsets.UTF_8);
                    if (status.contains("\"status\":\"Failure\"")) {
                        String msg = extractMessage(status);
                        session.sink.emit(session.id, ("\r\n[exec error] " + msg + "\r\n").getBytes(StandardCharsets.UTF_8), false, "");
                    }
                }
                default -> { }
            }
        }

        private String extractMessage(String json) {
            int i = json.indexOf("\"message\":\"");
            if (i < 0) return json;
            int start = i + 11;
            int end = json.indexOf('"', start);
            return end > start ? json.substring(start, end) : json;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            finish(session, "");
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            finish(session, "Exec stream error: " + rootMessage(error));
        }
    }
}
