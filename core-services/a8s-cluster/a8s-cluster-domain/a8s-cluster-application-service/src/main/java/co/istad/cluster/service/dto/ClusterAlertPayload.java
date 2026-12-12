package co.istad.cluster.service.dto;

import java.util.UUID;

public record ClusterAlertPayload(
        UUID workspaceId,
        UUID clusterId,
        String clusterName,
        String clusterMode,
        String category,
        String severity,
        String alertKey,
        String summary,
        String details
) {
}
