package co.istad.workspace.domain.command;

import co.istad.workspace.domain.valueobject.ResourceQuota;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record UpdateWorkspaceQuotaCommand(
        @TargetAggregateIdentifier
        UUID workspaceId,
        ResourceQuota newQuota
) {}
