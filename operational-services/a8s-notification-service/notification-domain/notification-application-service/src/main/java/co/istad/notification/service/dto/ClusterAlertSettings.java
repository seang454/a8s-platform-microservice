package co.istad.notification.service.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ClusterAlertSettings(
        UUID id,
        UUID workspaceId,
        UUID clusterId,
        boolean emailEnabled,
        List<String> recipientEmails,
        boolean alertOnDisconnect,
        boolean alertOnNodeUnhealthy,
        boolean alertOnPodCrash,
        boolean alertOnMetricThreshold,
        boolean alertOnLifecycle,
        int cooldownMinutes,
        boolean sendResolvedEmail,
        Instant updatedAt
) {
    public static ClusterAlertSettings defaultFor(UUID workspaceId, UUID clusterId) {
        return new ClusterAlertSettings(
                null,
                workspaceId,
                clusterId,
                false,
                List.of(),
                true,
                true,
                true,
                true,
                true,
                15,
                true,
                null
        );
    }
}
