package co.istad.orchestrator.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateDeploymentRecordRequest(
        @NotNull(message = "Pipeline ID is required")
        UUID pipelineId,

        @NotBlank(message = "Commit hash is required")
        String commitHash,

        @NotBlank(message = "Branch name is required")
        String branchName,

        @NotBlank(message = "Image tag is required")
        String imageTag,

        String triggerSource
) {}
