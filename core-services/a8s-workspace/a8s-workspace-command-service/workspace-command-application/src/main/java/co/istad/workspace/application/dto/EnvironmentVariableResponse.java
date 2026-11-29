package co.istad.workspace.application.dto;

import java.time.Instant;
import java.util.UUID;

public record EnvironmentVariableResponse(
        UUID id,
        UUID environmentId,
        String key,
        String value,
        boolean secret,
        Instant createdAt
) {}
