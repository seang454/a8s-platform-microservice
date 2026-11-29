package co.istad.audit.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record RecordAuditLogRequest(
        @NotNull(message = "User UUID is required")
        UUID userUuid,
        String userEmail,
        UUID workspaceId,
        @NotBlank(message = "Action is required")
        String action,
        String resourceType,
        String resourceId,
        boolean success,
        String detailsJson
) {}
