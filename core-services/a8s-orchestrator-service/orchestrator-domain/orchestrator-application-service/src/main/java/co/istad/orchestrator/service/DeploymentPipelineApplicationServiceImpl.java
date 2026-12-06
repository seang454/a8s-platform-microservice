package co.istad.orchestrator.service;

import co.istad.orchestrator.domain.aggregate.DeploymentPipelineAggregate;
import co.istad.orchestrator.service.port.input.TriggerDeploymentPipelineUseCase;
import co.istad.orchestrator.service.port.output.ArgoCdGitOpsDeploymentPort;
import co.istad.orchestrator.service.port.output.DeploymentPipelineRepositoryPort;
import co.istad.orchestrator.service.port.output.PipelineEventPublisherPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class DeploymentPipelineApplicationServiceImpl implements TriggerDeploymentPipelineUseCase {

    private final DeploymentPipelineRepositoryPort repositoryPort;
    private final PipelineEventPublisherPort eventPublisherPort;

    @Autowired(required = false)
    private ArgoCdGitOpsDeploymentPort argoCdGitOpsDeploymentPort;

    @Override
    public DeploymentPipelineAggregate triggerPipeline(TriggerPipelineCommand command) {
        DeploymentPipelineAggregate pipeline = DeploymentPipelineAggregate.triggerPipeline(
                command.projectId(),
                command.clusterId(),
                command.pipelineName(),
                command.gitCommitHash()
        );
        DeploymentPipelineAggregate saved = repositoryPort.save(pipeline);
        if (eventPublisherPort != null) {
            eventPublisherPort.publishPipelineTriggered(saved);
        }

        if (argoCdGitOpsDeploymentPort != null) {
            try {
                String appName = "app-" + (command.projectId() != null ? command.projectId().toString().substring(0, 8) : "default");
                String revision = command.gitCommitHash() != null ? command.gitCommitHash() : "master";
                String targetClusterAgent = command.clusterId() != null
                        ? "cluster-" + command.clusterId()
                        : null;
                log.info("Triggering Argo CD GitOps deployment for app '{}' on cluster agent: {}", appName, targetClusterAgent);
                argoCdGitOpsDeploymentPort.deployOrSyncApplication(
                        appName,
                        targetClusterAgent,
                        "default",
                        null,
                        revision,
                        "apps"
                );
            } catch (Exception ex) {
                log.warn("Argo CD GitOps trigger failed (non-blocking): {}", ex.getMessage());
            }
        }

        return saved;
    }
}
