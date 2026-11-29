package co.istad.workspace.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record CreateProjectCommand(
        @TargetAggregateIdentifier
        UUID projectId,
        UUID workspaceId,
        UUID userUuid,
        String name,
        String architectureType,
        String repoUrl,
        String repoFullName,
        String branch,
        String framework,
        Integer appPort
) {}
