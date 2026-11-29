package co.istad.secret.service.port.input;

import co.istad.secret.domain.aggregate.SecretReferenceAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetSecretReferenceUseCase {
    Optional<SecretReferenceAggregate> getSecretById(UUID id);
    Optional<SecretReferenceAggregate> getSecretByWorkspaceAndKey(UUID workspaceId, String secretKey);
    List<SecretReferenceAggregate> getSecretsByWorkspaceId(UUID workspaceId);
}
