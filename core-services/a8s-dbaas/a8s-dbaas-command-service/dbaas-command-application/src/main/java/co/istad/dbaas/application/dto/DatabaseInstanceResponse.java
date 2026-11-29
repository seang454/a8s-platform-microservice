package co.istad.dbaas.application.dto;

import java.time.Instant;
import java.util.UUID;

public record DatabaseInstanceResponse(
        UUID id,
        UUID deploymentId,
        String instanceName,
        String role,
        int port,
        String host,
        String status,
        Instant createdAt
) {}
