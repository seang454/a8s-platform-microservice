package co.istad.backup.domain.event;

import co.istad.backup.domain.enums.BackupStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record BackupCompletedEvent(
        UUID backupId,
        String s3Bucket,
        String s3ObjectKey,
        long sizeBytes,
        BackupStatus status,
        Instant completedAt
) {}
