package co.istad.secret.application.dto;

import co.istad.secret.domain.aggregate.SecretReferenceAggregate;

import java.time.Instant;
import java.util.UUID;

public record SecretReferenceResponse(
        UUID id,
        UUID workspaceId,
        String secretKey,
        String vaultPath,
        int version,
        String description,
        Instant createdAt
) {
    public static SecretReferenceResponse fromDomain(SecretReferenceAggregate a) {
        return new SecretReferenceResponse(
                a.getId(),
                a.getWorkspaceId(),
                a.getSecretKey(),
                a.getVaultPath(),
                a.getVersion(),
                a.getDescription(),
                a.getCreatedAt()
        );
    }
}
