package co.istad.workspace.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SetEnvironmentVariableRequest(
        @NotNull(message = "Environment ID is required")
        UUID environmentId,

        @NotBlank(message = "Variable key is required")
        String key,

        @NotNull(message = "Variable value is required")
        String value,

        boolean secret
) {}
