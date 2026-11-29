package co.istad.terminal.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record StartTerminalSessionRequest(
        @NotNull(message = "User UUID is required")
        UUID userUuid,
        @NotNull(message = "Cluster ID is required")
        UUID clusterId,
        @NotBlank(message = "Namespace is required")
        String namespace,
        @NotBlank(message = "Pod name is required")
        String podName,
        String containerName
) {}
