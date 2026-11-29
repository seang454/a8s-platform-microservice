package co.istad.terminal.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record TerminalSessionStartedEvent(
        UUID sessionId,
        UUID userUuid,
        UUID clusterId,
        String namespace,
        String podName,
        String containerName,
        String status,
        Instant startedAt
) {}
