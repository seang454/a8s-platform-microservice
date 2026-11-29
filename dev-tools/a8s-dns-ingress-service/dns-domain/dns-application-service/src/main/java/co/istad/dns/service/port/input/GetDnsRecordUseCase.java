package co.istad.dns.service.port.input;

import co.istad.dns.domain.aggregate.DnsRecordAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetDnsRecordUseCase {
    Optional<DnsRecordAggregate> getDnsRecordById(UUID id);
    Optional<DnsRecordAggregate> getDnsRecordByHostname(String hostname);
    List<DnsRecordAggregate> getDnsRecordsByWorkspaceId(UUID workspaceId);
}
