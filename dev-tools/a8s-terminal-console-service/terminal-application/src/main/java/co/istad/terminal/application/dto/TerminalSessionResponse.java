package co.istad.terminal.application.dto;

import co.istad.terminal.domain.aggregate.TerminalSessionAggregate;

import java.time.Instant;
import java.util.UUID;

public record TerminalSessionResponse(
        UUID id,
        UUID userUuid,
        UUID clusterId,
        String namespace,
        String podName,
        String containerName,
        String status,
        Instant startedAt,
        Instant endedAt
) {
    public static TerminalSessionResponse fromDomain(TerminalSessionAggregate a) {
        return new TerminalSessionResponse(
                a.getId(),
                a.getUserUuid(),
                a.getClusterId(),
                a.getNamespace(),
                a.getPodName(),
                a.getContainerName(),
                a.getStatus(),
                a.getStartedAt(),
                a.getEndedAt()
        );
    }
}
