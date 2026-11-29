package co.istad.workspace.domain.command;

import co.istad.workspace.domain.enums.SubscriptionTier;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record CreateWorkspaceCommand(
        @TargetAggregateIdentifier
        UUID workspaceId,
        UUID userUuid,
        String name,
        String namespace,
        SubscriptionTier planTier
) {}
