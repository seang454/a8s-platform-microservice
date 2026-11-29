package co.istad.orchestrator.application.dto;

import java.time.Instant;
import java.util.UUID;

public record DeploymentRecordResponse(
        UUID id,
        UUID pipelineId,
        String commitHash,
        String branchName,
        String imageTag,
        String status,
        String buildLogsUrl,
        Instant startedAt,
        Instant completedAt
) {}
