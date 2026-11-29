package co.istad.billing.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record BillingAccountCreatedEvent(
        UUID accountId,
        UUID workspaceId,
        UUID userUuid,
        String tierName,
        String status,
        String currency,
        long balanceCents,
        Instant createdAt
) {}
