package co.istad.workspace.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateEnvironmentRequest(
        @NotNull(message = "Project ID is required")
        UUID projectId,

        @NotBlank(message = "Environment name is required")
        String name,

        @NotBlank(message = "Environment slug is required")
        String slug,

        String clusterNamespace,
        boolean production
) {}
