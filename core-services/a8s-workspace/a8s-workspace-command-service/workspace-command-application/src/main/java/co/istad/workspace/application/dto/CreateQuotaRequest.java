package co.istad.workspace.application.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateQuotaRequest(
        @NotNull(message = "Workspace ID is required")
        UUID workspaceId,

        @NotNull(message = "User UUID is required")
        UUID userUuid,

        @NotBlank(message = "Resource type is required")
        String resourceType,

        @Min(value = 1, message = "Requested amount must be at least 1")
        int requestedAmount,

        @NotBlank(message = "Reason is required")
        String reason
) {}
