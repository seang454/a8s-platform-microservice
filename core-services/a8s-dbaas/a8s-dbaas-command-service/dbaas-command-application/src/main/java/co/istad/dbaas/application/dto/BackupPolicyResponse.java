package co.istad.dbaas.application.dto;

import java.time.Instant;
import java.util.UUID;

public record BackupPolicyResponse(
        UUID id,
        UUID deploymentId,
        boolean enabled,
        String cronSchedule,
        int retentionDays,
        String destinationBucket,
        Instant createdAt
) {}
