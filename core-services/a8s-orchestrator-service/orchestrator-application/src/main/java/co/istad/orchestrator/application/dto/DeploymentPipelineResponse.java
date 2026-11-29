package co.istad.orchestrator.application.dto;

import co.istad.orchestrator.domain.aggregate.DeploymentPipelineAggregate;

import java.util.UUID;

public record DeploymentPipelineResponse(
        UUID id,
        UUID projectId,
        UUID clusterId,
        String pipelineName,
        String gitCommitHash,
        String currentStage,
        String status
) {
    public static DeploymentPipelineResponse from(DeploymentPipelineAggregate aggregate) {
        if (aggregate == null) return null;
        return new DeploymentPipelineResponse(
                aggregate.getId(),
                aggregate.getProjectId(),
                aggregate.getClusterId(),
                aggregate.getPipelineName(),
                aggregate.getGitCommitHash(),
                aggregate.getCurrentStage() != null ? aggregate.getCurrentStage().name() : null,
                aggregate.getStatus() != null ? aggregate.getStatus().name() : null
        );
    }
}
