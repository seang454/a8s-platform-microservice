package co.istad.dns.service.port.output;

import co.istad.dns.domain.aggregate.DnsRecordAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DnsRecordRepositoryPort {
    DnsRecordAggregate save(DnsRecordAggregate aggregate);
    Optional<DnsRecordAggregate> findById(UUID id);
    Optional<DnsRecordAggregate> findByHostname(String hostname);
    List<DnsRecordAggregate> findAllByWorkspaceId(UUID workspaceId);
    List<DnsRecordAggregate> findAllByClusterId(UUID clusterId);
    void deleteById(UUID id);
}
