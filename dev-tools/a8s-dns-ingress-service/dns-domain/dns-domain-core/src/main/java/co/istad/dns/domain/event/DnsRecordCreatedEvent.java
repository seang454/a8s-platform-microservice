package co.istad.dns.domain.event;

import co.istad.dns.domain.enums.DnsRecordType;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record DnsRecordCreatedEvent(
        UUID recordId,
        UUID workspaceId,
        UUID clusterId,
        String hostname,
        DnsRecordType recordType,
        String targetValue,
        int ttl,
        boolean proxied,
        Instant createdAt
) {}
