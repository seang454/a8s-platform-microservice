package co.istad.orchestrator.service.port.input;

import co.istad.orchestrator.domain.aggregate.DeploymentPipelineAggregate;

import java.util.UUID;

public interface TriggerDeploymentPipelineUseCase {
    DeploymentPipelineAggregate triggerPipeline(TriggerPipelineCommand command);

    record TriggerPipelineCommand(
            UUID projectId,
            UUID clusterId,
            String pipelineName,
            String gitCommitHash
    ) {}
}
