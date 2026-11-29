package co.istad.billing.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record SubscriptionPlanUpgradedEvent(
        UUID accountId,
        String newTierName,
        String stripeSubscriptionId,
        Instant updatedAt
) {}
