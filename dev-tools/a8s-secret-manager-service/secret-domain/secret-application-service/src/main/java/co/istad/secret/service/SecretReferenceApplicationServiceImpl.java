package co.istad.secret.service;

import co.istad.secret.domain.aggregate.SecretReferenceAggregate;
import co.istad.secret.service.port.input.CreateSecretReferenceUseCase;
import co.istad.secret.service.port.input.GetSecretReferenceUseCase;
import co.istad.secret.service.port.output.SecretReferenceRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class SecretReferenceApplicationServiceImpl implements CreateSecretReferenceUseCase, GetSecretReferenceUseCase {

    private final SecretReferenceRepositoryPort repositoryPort;

    @Override
    public SecretReferenceAggregate createSecretReference(CreateSecretReferenceCommand command) {
        SecretReferenceAggregate secret = SecretReferenceAggregate.createReference(
                command.workspaceId(),
                command.secretKey(),
                command.vaultPath(),
                command.description()
        );
        return repositoryPort.save(secret);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SecretReferenceAggregate> getSecretById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SecretReferenceAggregate> getSecretByWorkspaceAndKey(UUID workspaceId, String secretKey) {
        return repositoryPort.findByWorkspaceIdAndSecretKey(workspaceId, secretKey);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SecretReferenceAggregate> getSecretsByWorkspaceId(UUID workspaceId) {
        return repositoryPort.findAllByWorkspaceId(workspaceId);
    }
}
