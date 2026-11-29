package co.istad.dns.application.dto;

import co.istad.dns.domain.aggregate.DnsRecordAggregate;
import co.istad.dns.domain.enums.DnsRecordType;

import java.time.Instant;
import java.util.UUID;

public record DnsRecordResponse(
        UUID id,
        UUID workspaceId,
        UUID clusterId,
        String hostname,
        DnsRecordType recordType,
        String targetValue,
        int ttl,
        boolean proxied,
        Instant createdAt
) {
    public static DnsRecordResponse fromDomain(DnsRecordAggregate a) {
        return new DnsRecordResponse(
                a.getId(),
                a.getWorkspaceId(),
                a.getClusterId(),
                a.getHostname(),
                a.getRecordType(),
                a.getTargetValue(),
                a.getTtl(),
                a.isProxied(),
                a.getCreatedAt()
        );
    }
}
