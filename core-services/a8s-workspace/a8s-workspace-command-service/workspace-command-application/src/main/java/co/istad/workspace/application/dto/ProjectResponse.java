package co.istad.workspace.application.dto;

import co.istad.workspace.domain.aggregate.ProjectAggregate;

import java.time.Instant;
import java.util.UUID;

public record ProjectResponse(
        UUID id,
        UUID workspaceId,
        UUID userUuid,
        String name,
        String architectureType,
        String repoUrl,
        String branch,
        String framework,
        Integer appPort,
        String status,
        String deployUrl,
        boolean autoDeployEnabled,
        Instant createdAt
) {
    public static ProjectResponse from(ProjectAggregate aggregate) {
        return new ProjectResponse(
                aggregate.getId(),
                aggregate.getWorkspaceId(),
                aggregate.getUserUuid(),
                aggregate.getName(),
                aggregate.getArchitectureType(),
                aggregate.getRepoUrl(),
                aggregate.getBranch(),
                aggregate.getFramework(),
                aggregate.getAppPort(),
                aggregate.getStatus(),
                aggregate.getDeployUrl(),
                aggregate.isAutoDeployEnabled(),
                aggregate.getCreatedAt()
        );
    }
}
