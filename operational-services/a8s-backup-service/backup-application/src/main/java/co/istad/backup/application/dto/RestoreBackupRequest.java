package co.istad.backup.application.dto;

import java.util.UUID;

public record RestoreBackupRequest(
        UUID backupId,
        UUID targetDatabaseId,
        String restorePointType
) {}
