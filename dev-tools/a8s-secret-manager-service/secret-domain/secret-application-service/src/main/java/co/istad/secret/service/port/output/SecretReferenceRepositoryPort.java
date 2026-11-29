package co.istad.secret.service.port.output;

import co.istad.secret.domain.aggregate.SecretReferenceAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SecretReferenceRepositoryPort {
    SecretReferenceAggregate save(SecretReferenceAggregate aggregate);
    Optional<SecretReferenceAggregate> findById(UUID id);
    Optional<SecretReferenceAggregate> findByWorkspaceIdAndSecretKey(UUID workspaceId, String secretKey);
    List<SecretReferenceAggregate> findAllByWorkspaceId(UUID workspaceId);
    void deleteById(UUID id);
}
