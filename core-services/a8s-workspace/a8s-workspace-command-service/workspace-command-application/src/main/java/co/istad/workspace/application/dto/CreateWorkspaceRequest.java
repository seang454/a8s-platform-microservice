package co.istad.workspace.application.dto;

import co.istad.workspace.domain.enums.SubscriptionTier;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateWorkspaceRequest(
        @NotNull(message = "User UUID is required")
        UUID userUuid,

        @NotBlank(message = "Workspace name is required")
        @Size(min = 2, max = 50, message = "Workspace name must be between 2 and 50 characters")
        String name,

        @NotBlank(message = "Namespace is required")
        String namespace,

        @NotNull(message = "Plan tier is required")
        SubscriptionTier planTier
) {}
