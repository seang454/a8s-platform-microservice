package co.istad.dbaas.application.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SetBackupPolicyRequest(
        @NotNull(message = "Deployment ID is required")
        UUID deploymentId,

        boolean enabled,

        @NotBlank(message = "Cron schedule is required")
        String cronSchedule,

        @Min(value = 1, message = "Retention days must be at least 1")
        int retentionDays,

        @NotBlank(message = "Destination bucket is required")
        String destinationBucket
) {}
