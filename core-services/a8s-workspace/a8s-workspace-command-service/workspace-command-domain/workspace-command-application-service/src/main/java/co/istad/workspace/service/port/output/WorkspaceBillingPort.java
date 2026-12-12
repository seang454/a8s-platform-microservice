package co.istad.workspace.service.port.output;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkspaceBillingPort {

    record WorkspaceBillingRecord(
            UUID id,
            UUID userUuid,
            String name,
            String planTier,
            String billingStatus,
            Instant currentPeriodStart,
            Instant currentPeriodEnd,
            Instant gracePeriodEndsAt,
            String lastNotifiedStage,
            int projectCount
    ) {}

    Optional<WorkspaceBillingRecord> findByWorkspaceId(UUID workspaceId);

    Optional<WorkspaceBillingRecord> findFirstByUserUuid(UUID userUuid);

    List<WorkspaceBillingRecord> findAll();

    void updateBillingState(
            UUID workspaceId,
            String planTier,
            String billingStatus,
            Instant currentPeriodStart,
            Instant currentPeriodEnd,
            Instant gracePeriodEndsAt,
            String lastNotifiedStage
    );
}
