package co.istad.cluster.application.agent;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Short-lived single-use tickets that authorize one browser WebSocket to open one exec session.
 * The ticket is minted by an authenticated admin REST call, then presented on the WebSocket
 * handshake (browsers cannot attach Authorization headers to WebSocket connections).
 */
@Component
public class ExecTicketService {

    private static final long TTL_SECONDS = 30;

    public record ExecTicket(UUID clusterId, String user, String namespace, String pod, String container, Instant expiresAt) {}

    private final SecureRandom random = new SecureRandom();
    private final Map<String, ExecTicket> tickets = new ConcurrentHashMap<>();

    public String issue(UUID clusterId, String user, String namespace, String pod, String container) {
        purgeExpired();
        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        tickets.put(token, new ExecTicket(clusterId, user, namespace, pod, container,
                Instant.now().plusSeconds(TTL_SECONDS)));
        return token;
    }

    /** Returns the ticket and invalidates it (single use). */
    public Optional<ExecTicket> consume(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        ExecTicket ticket = tickets.remove(token);
        if (ticket == null || ticket.expiresAt().isBefore(Instant.now())) return Optional.empty();
        return Optional.of(ticket);
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        tickets.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(now));
    }
}
