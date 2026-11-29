package co.istad.security.dataaccess.adapter;


import lombok.RequiredArgsConstructor;
import co.istad.security.dataaccess.document.SecurityScanJobDocument;
import co.istad.security.dataaccess.mapper.SecurityScanJobDataAccessMapper;
import co.istad.security.dataaccess.repository.SecurityScanJobMongoRepository;
import co.istad.security.domain.aggregate.SecurityScanJobAggregate;
import co.istad.security.service.port.output.SecurityScanJobRepositoryPort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class SecurityScanJobRepositoryAdapter implements SecurityScanJobRepositoryPort {

    private final SecurityScanJobMongoRepository repository;
    private final SecurityScanJobDataAccessMapper mapper;

    

    @Override
    public SecurityScanJobAggregate save(SecurityScanJobAggregate aggregate) {
        SecurityScanJobDocument doc = mapper.toDocument(aggregate);
        SecurityScanJobDocument saved = repository.save(doc);
        return mapper.toDomain(saved);
    }

    @Override
    public Optional<SecurityScanJobAggregate> findById(UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<SecurityScanJobAggregate> findAllByProjectId(UUID projectId) {
        return repository.findAllByProjectId(projectId)
                .stream()
                .map(mapper::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
