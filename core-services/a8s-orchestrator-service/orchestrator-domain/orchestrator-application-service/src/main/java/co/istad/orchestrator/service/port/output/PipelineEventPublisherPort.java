package co.istad.orchestrator.service.port.output;

import co.istad.orchestrator.domain.aggregate.DeploymentPipelineAggregate;

public interface PipelineEventPublisherPort {
    void publishPipelineTriggered(DeploymentPipelineAggregate pipeline);
    void publishPipelineCompleted(DeploymentPipelineAggregate pipeline);
}
