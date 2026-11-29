package co.istad.dbaas.application.dto;

import java.time.Instant;
import java.util.UUID;

public record BackupRunResponse(
        UUID id,
        UUID policyId,
        String status,
        String backupFilePath,
        long sizeBytes,
        Instant startedAt,
        Instant completedAt
) {}
