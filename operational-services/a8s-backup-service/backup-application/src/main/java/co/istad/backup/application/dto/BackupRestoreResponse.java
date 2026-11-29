package co.istad.backup.application.dto;

import java.time.Instant;
import java.util.UUID;

public record BackupRestoreResponse(
        UUID restoreJobId,
        UUID backupId,
        UUID targetDatabaseId,
        String status,
        String message,
        Instant startedAt
) {}
