package co.istad.orchestrator.application.rest;

import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.orchestrator.application.dto.DeploymentPipelineResponse;
import co.istad.orchestrator.application.dto.TriggerPipelineRequest;
import co.istad.orchestrator.domain.aggregate.DeploymentPipelineAggregate;
import co.istad.orchestrator.service.port.input.TriggerDeploymentPipelineUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pipelines")
@RequiredArgsConstructor
public class DeploymentPipelineController {

    private final TriggerDeploymentPipelineUseCase triggerDeploymentPipelineUseCase;
    private final WorkspaceOwnershipGuard workspaceOwnershipGuard;

    @PostMapping("/trigger")
    public ResponseEntity<DeploymentPipelineResponse> trigger(
            @Valid @RequestBody TriggerPipelineRequest request,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessProject(request.projectId(), authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        TriggerDeploymentPipelineUseCase.TriggerPipelineCommand command = new TriggerDeploymentPipelineUseCase.TriggerPipelineCommand(
                request.projectId(),
                request.clusterId(),
                request.pipelineName(),
                request.gitCommitHash()
        );
        DeploymentPipelineAggregate aggregate = triggerDeploymentPipelineUseCase.triggerPipeline(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(DeploymentPipelineResponse.from(aggregate));
    }
}
