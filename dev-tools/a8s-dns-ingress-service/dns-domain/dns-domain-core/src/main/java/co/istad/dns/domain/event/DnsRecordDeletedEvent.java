package co.istad.dns.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record DnsRecordDeletedEvent(
        UUID recordId,
        Instant deletedAt
) {}
