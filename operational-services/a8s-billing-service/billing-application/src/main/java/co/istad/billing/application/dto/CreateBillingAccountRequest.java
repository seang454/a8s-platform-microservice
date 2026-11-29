package co.istad.billing.application.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateBillingAccountRequest(
        @NotNull(message = "Workspace ID is required")
        UUID workspaceId,
        @NotNull(message = "User UUID is required")
        UUID userUuid
) {}
