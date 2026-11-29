package co.istad.dns.domain.command;

import co.istad.dns.domain.enums.DnsRecordType;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record CreateDnsRecordCommand(
        @TargetAggregateIdentifier
        UUID recordId,
        UUID workspaceId,
        UUID clusterId,
        String hostname,
        DnsRecordType recordType,
        String targetValue,
        int ttl,
        boolean proxied
) {}
