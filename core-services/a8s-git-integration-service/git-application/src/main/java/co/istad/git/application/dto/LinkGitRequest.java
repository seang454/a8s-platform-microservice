package co.istad.git.application.dto;

import co.istad.git.domain.enums.GitProvider;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record LinkGitRequest(
        @NotNull(message = "Workspace ID is required")
        UUID workspaceId,

        @NotNull(message = "User UUID is required")
        UUID userUuid,

        @NotNull(message = "Git provider is required")
        GitProvider provider,

        @NotBlank(message = "Repository URL is required")
        String repositoryUrl,

        String defaultBranch
) {}
