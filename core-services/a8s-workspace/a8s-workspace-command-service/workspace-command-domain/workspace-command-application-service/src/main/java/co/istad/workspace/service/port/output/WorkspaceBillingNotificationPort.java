package co.istad.workspace.service.port.output;

import java.time.Instant;
import java.util.UUID;

public interface WorkspaceBillingNotificationPort {
    void publishBillingAlert(
            UUID workspaceId,
            UUID userUuid,
            String workspaceName,
            String planTier,
            String stage,
            String message,
            Instant periodEnd
    );
}
