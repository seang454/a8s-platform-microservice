package co.istad.backup.domain.event;

import co.istad.backup.domain.enums.BackupStatus;
import co.istad.backup.domain.enums.BackupType;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record BackupInitiatedEvent(
        UUID backupId,
        UUID databaseId,
        UUID workspaceId,
        String backupName,
        BackupType type,
        BackupStatus status,
        Instant initiatedAt
) {}
