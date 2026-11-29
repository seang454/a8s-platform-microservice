package co.istad.dbaas.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateDatabaseInstanceRequest(
        @NotNull(message = "Deployment ID is required")
        UUID deploymentId,

        @NotBlank(message = "Instance name is required")
        String instanceName,

        @NotBlank(message = "Role is required")
        String role,

        int port,

        @NotBlank(message = "Host is required")
        String host
) {}
