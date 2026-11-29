package co.istad.backup.application.dto;

import co.istad.backup.domain.aggregate.DatabaseBackupAggregate;
import co.istad.backup.domain.enums.BackupStatus;
import co.istad.backup.domain.enums.BackupType;

import java.util.UUID;

public record DatabaseBackupResponse(
        UUID id,
        UUID databaseId,
        UUID workspaceId,
        String backupName,
        BackupType type,
        BackupStatus status,
        String s3Bucket,
        String s3ObjectKey,
        long sizeBytes
) {
    public static DatabaseBackupResponse fromDomain(DatabaseBackupAggregate a) {
        return new DatabaseBackupResponse(
                a.getId(),
                a.getDatabaseId(),
                a.getWorkspaceId(),
                a.getBackupName(),
                a.getType(),
                a.getStatus(),
                a.getS3Bucket(),
                a.getS3ObjectKey(),
                a.getSizeBytes()
        );
    }
}
