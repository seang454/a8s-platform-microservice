package co.istad.orchestrator.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TriggerPipelineRequest(
        @NotNull(message = "Project ID is required")
        UUID projectId,

        @NotNull(message = "Cluster ID is required")
        UUID clusterId,

        @NotBlank(message = "Pipeline name is required")
        String pipelineName,

        @NotBlank(message = "Git commit hash is required")
        String gitCommitHash
) {}
