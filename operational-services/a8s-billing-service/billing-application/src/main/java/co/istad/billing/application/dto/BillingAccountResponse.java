package co.istad.billing.application.dto;

import co.istad.billing.domain.aggregate.BillingAccountAggregate;

import java.util.UUID;

public record BillingAccountResponse(
        UUID id,
        UUID workspaceId,
        UUID userUuid,
        String stripeCustomerId,
        String stripeSubscriptionId,
        String tierName,
        String status,
        String currency,
        long balanceCents
) {
    public static BillingAccountResponse fromDomain(BillingAccountAggregate a) {
        return new BillingAccountResponse(
                a.getId(),
                a.getWorkspaceId(),
                a.getUserUuid(),
                a.getStripeCustomerId(),
                a.getStripeSubscriptionId(),
                a.getTierName(),
                a.getStatus(),
                a.getCurrency(),
                a.getBalanceCents()
        );
    }
}
