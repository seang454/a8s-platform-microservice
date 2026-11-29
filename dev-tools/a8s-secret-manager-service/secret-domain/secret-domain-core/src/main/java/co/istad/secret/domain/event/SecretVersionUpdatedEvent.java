package co.istad.secret.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record SecretVersionUpdatedEvent(
        UUID secretId,
        int newVersion,
        Instant updatedAt
) {}
