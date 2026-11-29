package co.istad.workspace.application.dto;

import java.time.Instant;
import java.util.UUID;

public record MicroserviceResponse(
        UUID id,
        UUID environmentId,
        String name,
        String serviceType,
        String containerImage,
        Integer containerPort,
        Integer replicas,
        String status,
        String ingressUrl,
        Instant createdAt
) {}
