package co.istad.backup.application.dto;

import co.istad.backup.domain.enums.BackupType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record InitiateBackupRequest(
        @NotNull(message = "Database ID is required")
        UUID databaseId,
        @NotNull(message = "Workspace ID is required")
        UUID workspaceId,
        @NotBlank(message = "Backup name is required")
        String name,
        BackupType type
) {}
