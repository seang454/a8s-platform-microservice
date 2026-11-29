package co.istad.billing.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record UpgradeSubscriptionPlanCommand(
        @TargetAggregateIdentifier
        UUID accountId,
        String newTierName,
        String stripeSubscriptionId
) {}
