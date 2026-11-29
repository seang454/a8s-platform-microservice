package co.istad.billing.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record CreateBillingAccountCommand(
        @TargetAggregateIdentifier
        UUID accountId,
        UUID workspaceId,
        UUID userUuid,
        String tierName
) {}
