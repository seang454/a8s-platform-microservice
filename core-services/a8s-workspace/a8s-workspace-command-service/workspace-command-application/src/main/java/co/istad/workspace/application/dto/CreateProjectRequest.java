package co.istad.workspace.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateProjectRequest(
        @NotNull(message = "Workspace ID is required")
        UUID workspaceId,

        @NotNull(message = "User UUID is required")
        UUID userUuid,

        @NotBlank(message = "Project name is required")
        String name,

        @NotBlank(message = "Architecture type is required")
        String architectureType,

        @NotBlank(message = "Repository URL is required")
        String repoUrl,

        String repoFullName,
        String repoProvider,
        String branch,
        String framework,
        Integer appPort,
        boolean autoDeployEnabled
) {}
