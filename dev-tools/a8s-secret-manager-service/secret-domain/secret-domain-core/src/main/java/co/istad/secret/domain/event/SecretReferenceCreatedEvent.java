package co.istad.secret.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record SecretReferenceCreatedEvent(
        UUID secretId,
        UUID workspaceId,
        String secretKey,
        String vaultPath,
        int version,
        String description,
        Instant createdAt
) {}
