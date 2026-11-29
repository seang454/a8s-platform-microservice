package co.istad.ai.application.dto;

import java.util.UUID;

public record DiagnosePodErrorRequest(
        UUID workspaceId,
        UUID clusterId,
        String podName,
        String namespace,
        String errorLogs
) {}
