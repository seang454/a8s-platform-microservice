package co.istad.workspace.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateMicroserviceRequest(
        @NotNull(message = "Environment ID is required")
        UUID environmentId,

        @NotBlank(message = "Microservice name is required")
        String name,

        @NotBlank(message = "Service type is required")
        String serviceType,

        @NotBlank(message = "Container image is required")
        String containerImage,

        @NotNull(message = "Container port is required")
        Integer containerPort,

        Integer replicas,
        String healthCheckPath
) {}
