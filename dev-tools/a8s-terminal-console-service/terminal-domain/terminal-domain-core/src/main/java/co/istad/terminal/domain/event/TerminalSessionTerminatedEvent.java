package co.istad.terminal.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record TerminalSessionTerminatedEvent(
        UUID sessionId,
        String status,
        Instant endedAt
) {}
