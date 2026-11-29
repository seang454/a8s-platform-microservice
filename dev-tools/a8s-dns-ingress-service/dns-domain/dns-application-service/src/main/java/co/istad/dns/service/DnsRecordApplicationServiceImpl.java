package co.istad.dns.service;

import co.istad.dns.domain.aggregate.DnsRecordAggregate;
import co.istad.dns.service.port.input.CreateDnsRecordUseCase;
import co.istad.dns.service.port.input.GetDnsRecordUseCase;
import co.istad.dns.service.port.output.DnsRecordRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class DnsRecordApplicationServiceImpl implements CreateDnsRecordUseCase, GetDnsRecordUseCase {

    private final DnsRecordRepositoryPort repositoryPort;

    @Override
    public DnsRecordAggregate createDnsRecord(CreateDnsRecordCommand command) {
        DnsRecordAggregate record = DnsRecordAggregate.createNew(
                command.workspaceId(),
                command.clusterId(),
                command.hostname(),
                command.type(),
                command.targetValue(),
                command.ttl(),
                command.proxied()
        );
        return repositoryPort.save(record);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DnsRecordAggregate> getDnsRecordById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DnsRecordAggregate> getDnsRecordByHostname(String hostname) {
        return repositoryPort.findByHostname(hostname);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DnsRecordAggregate> getDnsRecordsByWorkspaceId(UUID workspaceId) {
        return repositoryPort.findAllByWorkspaceId(workspaceId);
    }
}
