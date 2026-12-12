package co.istad.workspace.application.service;

import co.istad.workspace.domain.enums.SubscriptionTier;
import co.istad.workspace.service.port.output.WorkspaceBillingNotificationPort;
import co.istad.workspace.service.port.output.WorkspaceBillingPort;
import co.istad.workspace.service.port.output.WorkspaceBillingPort.WorkspaceBillingRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkspaceBillingLifecycleService {

    @Value("${a8s.billing.workspace.due-soon-window:5d}")
    private Duration dueSoonWindow = Duration.ofDays(5);

    @Value("${a8s.billing.workspace.grace-period:5d}")
    private Duration gracePeriod = Duration.ofDays(5);

    @Value("${a8s.billing.workspace.period:30d}")
    private Duration billingPeriod = Duration.ofDays(30);

    private final WorkspaceBillingPort billingPort;
    private final WorkspaceBillingNotificationPort notificationPort;

    public record TierLimits(
            String planTier,
            int maxProjects,
            int maxByocClusters,
            int maxTeamMembers,
            int maxCpu,
            String maxMemory,
            String maxStorage,
            int maxCustomDomains,
            boolean customDomainsAllowed,
            boolean backupsAllowed,
            boolean microserviceDeploymentsAllowed,
            boolean haDatabaseAllowed
    ) {}

    public TierLimits limitsForTier(String rawTier) {
        String norm = (rawTier == null || rawTier.isBlank()) ? "FREE" : rawTier.trim().toUpperCase(Locale.ROOT);
        if ("EDUCATION".equals(norm)) norm = "EDU";
        return switch (norm) {
            case "EDU" -> new TierLimits("EDU", 5, 2, 3, 6, "6Gi", "30Gi", 1, true, true, false, false);
            case "PLUS" -> new TierLimits("PLUS", 15, 3, 5, 6, "6Gi", "30Gi", 3, true, true, false, false);
            case "PRO" -> new TierLimits("PRO", -1, 10, 20, 8, "8Gi", "50Gi", 10, true, true, true, false);
            case "PREMIUM" -> new TierLimits("PREMIUM", -1, -1, -1, 8, "8Gi", "100Gi", -1, true, true, true, true);
            default -> new TierLimits("FREE", 3, 1, 1, 4, "4Gi", "15Gi", 0, false, false, false, false);
        };
    }

    public Map<String, Object> buildEntitlements(UUID workspaceId, UUID callerUserId) {
        WorkspaceBillingRecord ws = null;
        if (workspaceId != null) {
            ws = billingPort.findByWorkspaceId(workspaceId).orElse(null);
        }
        if (ws == null && callerUserId != null) {
            ws = billingPort.findFirstByUserUuid(callerUserId).orElse(null);
        }

        String rawTier = ws != null && ws.planTier() != null ? ws.planTier() : SubscriptionTier.FREE.name();
        TierLimits limits = limitsForTier(rawTier);
        String billingStatus = ws != null && ws.billingStatus() != null ? ws.billingStatus() : "ACTIVE";
        int usedProjects = ws != null ? ws.projectCount() : 0;
        boolean unlimitedProjects = limits.maxProjects() < 0;
        int usagePercent = (!unlimitedProjects && limits.maxProjects() > 0)
                ? (int) Math.min(100, Math.round((usedProjects * 100.0) / limits.maxProjects()))
                : 0;

        boolean billingBlocked = "PAST_DUE".equalsIgnoreCase(billingStatus) || "SUSPENDED".equalsIgnoreCase(billingStatus);
        boolean quotaFull = !unlimitedProjects && usedProjects >= limits.maxProjects();
        boolean canCreateResources = !billingBlocked && !quotaFull;

        String warningMessage = null;
        if ("SUSPENDED".equalsIgnoreCase(billingStatus)) {
            warningMessage = "Workspace subscription is SUSPENDED due to unpaid renewal. Pay renewal to restore deployments.";
        } else if ("PAST_DUE".equalsIgnoreCase(billingStatus)) {
            warningMessage = "Monthly renewal is PAST DUE (Grace Period). New creations are blocked until paid.";
        } else if ("DUE_SOON".equalsIgnoreCase(billingStatus)) {
            warningMessage = "Monthly subscription renewal is due soon. Renew with Bakong KHQR to avoid interruption.";
        } else if (quotaFull) {
            warningMessage = "Workspace project quota is 100% full (" + usedProjects + "/" + limits.maxProjects() + "). Upgrade your plan to add more.";
        } else if (!unlimitedProjects && usagePercent >= 80) {
            warningMessage = "You have used " + usagePercent + "% of your " + limits.planTier() + " plan project quota.";
            if (ws != null && !"QUOTA_80".equals(ws.lastNotifiedStage()) && "ACTIVE".equalsIgnoreCase(billingStatus)) {
                billingPort.updateBillingState(ws.id(), limits.planTier(), billingStatus,
                        ws.currentPeriodStart(), ws.currentPeriodEnd(), ws.gracePeriodEndsAt(), "QUOTA_80");
                notificationPort.publishBillingAlert(ws.id(), ws.userUuid(), ws.name(),
                        limits.planTier(), "QUOTA_80", warningMessage, ws.currentPeriodEnd());
            }
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        if (ws != null) {
            resp.put("workspaceId", ws.id());
            resp.put("currentPeriodEnd", ws.currentPeriodEnd());
            resp.put("gracePeriodEndsAt", ws.gracePeriodEndsAt());
        }
        resp.put("planTier", limits.planTier());
        resp.put("billingStatus", billingStatus);
        resp.put("maxProjects", limits.maxProjects());
        resp.put("usedProjects", usedProjects);
        resp.put("usagePercent", usagePercent);
        resp.put("maxByocClusters", limits.maxByocClusters());
        resp.put("maxTeamMembers", limits.maxTeamMembers());
        resp.put("maxCpu", limits.maxCpu());
        resp.put("maxMemory", limits.maxMemory());
        resp.put("maxStorage", limits.maxStorage());
        resp.put("maxCustomDomains", limits.maxCustomDomains());
        resp.put("customDomainsAllowed", limits.customDomainsAllowed());
        resp.put("backupsAllowed", limits.backupsAllowed());
        resp.put("microserviceDeploymentsAllowed", limits.microserviceDeploymentsAllowed());
        resp.put("haDatabaseAllowed", limits.haDatabaseAllowed());
        resp.put("canCreateResources", canCreateResources);
        resp.put("warningMessage", warningMessage);
        return resp;
    }

    @Scheduled(cron = "${a8s.billing.workspace.cron:0 0 2 * * *}")
    public void evaluateMonthlySubscriptions() {
        Instant now = Instant.now();
        for (WorkspaceBillingRecord ws : billingPort.findAll()) {
            evaluateAndPersist(ws, now);
        }
    }

    public boolean evaluateAndPersist(WorkspaceBillingRecord ws, Instant now) {
        String tier = ws.planTier() != null ? ws.planTier().toUpperCase(Locale.ROOT) : "FREE";
        if ("FREE".equals(tier) || ws.currentPeriodEnd() == null) {
            return false;
        }
        String currentStatus = ws.billingStatus() != null ? ws.billingStatus().toUpperCase(Locale.ROOT) : "ACTIVE";
        Instant periodEnd = ws.currentPeriodEnd();

        if (now.isAfter(periodEnd)) {
            Instant graceEnd = ws.gracePeriodEndsAt() != null ? ws.gracePeriodEndsAt() : periodEnd.plus(gracePeriod);
            String target = now.isAfter(graceEnd) ? "SUSPENDED" : "PAST_DUE";
            if (!target.equals(currentStatus) || !target.equals(ws.lastNotifiedStage())) {
                billingPort.updateBillingState(ws.id(), tier, target, ws.currentPeriodStart(), periodEnd, graceEnd, target);
                String msg = "SUSPENDED".equals(target)
                        ? "Workspace suspended due to unpaid renewal. Renew to restore deployments."
                        : "Monthly renewal is past due (Grace Period). Pay now to avoid suspension.";
                notificationPort.publishBillingAlert(ws.id(), ws.userUuid(), ws.name(), tier, target, msg, periodEnd);
                return true;
            }
            return false;
        }

        if (!now.isBefore(periodEnd.minus(dueSoonWindow)) && !"DUE_SOON".equals(ws.lastNotifiedStage())) {
            billingPort.updateBillingState(ws.id(), tier, "DUE_SOON", ws.currentPeriodStart(), periodEnd, ws.gracePeriodEndsAt(), "DUE_SOON");
            notificationPort.publishBillingAlert(ws.id(), ws.userUuid(), ws.name(), tier, "DUE_SOON",
                    "Monthly renewal due soon. Renew with Bakong KHQR before " + periodEnd + ".", periodEnd);
            return true;
        }
        return false;
    }

    public Map<String, Object> renewWorkspace(UUID workspaceId, String planTier) {
        WorkspaceBillingRecord ws = billingPort.findByWorkspaceId(workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("Workspace not found: " + workspaceId));
        Instant now = Instant.now();
        String nextTier = (planTier != null && !planTier.isBlank()) ? planTier.trim().toUpperCase(Locale.ROOT) : ws.planTier();
        Instant base = (ws.currentPeriodEnd() != null && ws.currentPeriodEnd().isAfter(now))
                ? ws.currentPeriodEnd()
                : now;
        billingPort.updateBillingState(ws.id(), nextTier, "ACTIVE", now, base.plus(billingPeriod), null, null);
        return buildEntitlements(ws.id(), ws.userUuid());
    }
}
