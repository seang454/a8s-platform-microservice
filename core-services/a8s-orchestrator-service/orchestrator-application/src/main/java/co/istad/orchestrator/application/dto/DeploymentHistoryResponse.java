package co.istad.orchestrator.application.dto;

import java.time.Instant;
import java.util.UUID;

public record DeploymentHistoryResponse(
        UUID id,
        UUID recordId,
        String stepName,
        String status,
        String outputLog,
        long durationMs,
        Instant timestamp
) {}
