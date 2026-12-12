package co.istad.workspace.dataaccess.adapter;

import co.istad.workspace.dataaccess.entity.WorkspaceJpaEntity;
import co.istad.workspace.dataaccess.repository.ProjectJpaRepository;
import co.istad.workspace.dataaccess.repository.WorkspaceJpaRepository;
import co.istad.workspace.service.port.output.WorkspaceBillingPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WorkspaceBillingAdapter implements WorkspaceBillingPort {

    private final WorkspaceJpaRepository workspaceRepo;
    private final ProjectJpaRepository projectRepo;

    @Override
    public Optional<WorkspaceBillingRecord> findByWorkspaceId(UUID workspaceId) {
        return workspaceRepo.findById(workspaceId).map(this::toRecord);
    }

    @Override
    public Optional<WorkspaceBillingRecord> findFirstByUserUuid(UUID userUuid) {
        return workspaceRepo.findAllByUserUuid(userUuid).stream().findFirst().map(this::toRecord);
    }

    @Override
    public List<WorkspaceBillingRecord> findAll() {
        return workspaceRepo.findAll().stream().map(this::toRecord).toList();
    }

    @Override
    @Transactional
    public void updateBillingState(
            UUID workspaceId,
            String planTier,
            String billingStatus,
            Instant currentPeriodStart,
            Instant currentPeriodEnd,
            Instant gracePeriodEndsAt,
            String lastNotifiedStage
    ) {
        workspaceRepo.findById(workspaceId).ifPresent(ws -> {
            if (planTier != null) ws.setPlanTier(planTier);
            if (billingStatus != null) ws.setBillingStatus(billingStatus);
            ws.setCurrentPeriodStart(currentPeriodStart);
            ws.setCurrentPeriodEnd(currentPeriodEnd);
            ws.setGracePeriodEndsAt(gracePeriodEndsAt);
            ws.setLastNotifiedStage(lastNotifiedStage);
            ws.setUpdatedAt(Instant.now());
            workspaceRepo.save(ws);
        });
    }

    private WorkspaceBillingRecord toRecord(WorkspaceJpaEntity ws) {
        int projectCount = projectRepo.findAllByWorkspaceId(ws.getId()).size();
        return new WorkspaceBillingRecord(
                ws.getId(),
                ws.getUserUuid(),
                ws.getName(),
                ws.getPlanTier(),
                ws.getBillingStatus(),
                ws.getCurrentPeriodStart(),
                ws.getCurrentPeriodEnd(),
                ws.getGracePeriodEndsAt(),
                ws.getLastNotifiedStage(),
                projectCount
        );
    }
}
