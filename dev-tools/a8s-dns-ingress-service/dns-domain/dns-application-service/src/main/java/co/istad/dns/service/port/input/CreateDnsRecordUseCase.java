package co.istad.dns.service.port.input;

import co.istad.dns.domain.aggregate.DnsRecordAggregate;
import co.istad.dns.domain.enums.DnsRecordType;

import java.util.UUID;

public interface CreateDnsRecordUseCase {
    DnsRecordAggregate createDnsRecord(CreateDnsRecordCommand command);

    record CreateDnsRecordCommand(
            UUID workspaceId,
            UUID clusterId,
            String hostname,
            DnsRecordType type,
            String targetValue,
            int ttl,
            boolean proxied
    ) {}
}
