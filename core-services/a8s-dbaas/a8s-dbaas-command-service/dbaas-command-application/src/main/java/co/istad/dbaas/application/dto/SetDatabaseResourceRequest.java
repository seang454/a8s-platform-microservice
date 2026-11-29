package co.istad.dbaas.application.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SetDatabaseResourceRequest(
        @NotNull(message = "Deployment ID is required")
        UUID deploymentId,

        @Min(value = 100, message = "CPU millicores must be at least 100")
        int cpuMillicores,

        @Min(value = 128, message = "Memory MB must be at least 128")
        int memoryMb,

        @Min(value = 1, message = "Storage GB must be at least 1")
        int storageGb,

        String storageClass
) {}
