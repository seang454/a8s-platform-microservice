package co.istad.secret.service.port.input;

import co.istad.secret.domain.aggregate.SecretReferenceAggregate;

import java.util.UUID;

public interface CreateSecretReferenceUseCase {
    SecretReferenceAggregate createSecretReference(CreateSecretReferenceCommand command);

    record CreateSecretReferenceCommand(
            UUID workspaceId,
            String secretKey,
            String vaultPath,
            String description
    ) {}
}
