package co.istad.audit.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.audit.dataaccess.document.AuditLogDocument;
import co.istad.audit.dataaccess.mapper.AuditLogDataAccessMapper;
import co.istad.audit.dataaccess.repository.AuditLogMongoRepository;
import co.istad.audit.domain.aggregate.AuditLogAggregate;
import co.istad.audit.service.port.output.AuditLogRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class AuditLogRepositoryAdapter implements AuditLogRepositoryPort {

    private final AuditLogMongoRepository repository;
    private final AuditLogDataAccessMapper mapper;

    

    @Override
    public AuditLogAggregate save(AuditLogAggregate aggregate) {
        AuditLogDocument doc = mapper.toDocument(aggregate);
        AuditLogDocument saved = repository.save(doc);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<AuditLogAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<AuditLogAggregate> findAllByUserUuid(UUID userUuid) {
        return repository.findAllByUserUuid(userUuid)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<AuditLogAggregate> findAllByWorkspaceId(UUID workspaceId) {
        return repository.findAllByWorkspaceId(workspaceId)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }
}
