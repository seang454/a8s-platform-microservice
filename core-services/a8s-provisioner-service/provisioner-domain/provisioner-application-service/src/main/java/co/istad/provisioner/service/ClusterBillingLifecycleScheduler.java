package co.istad.provisioner.service;

import co.istad.provisioner.domain.enums.ProvisionedClusterStatus;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.service.port.input.ClusterProvisioningUseCase;
import co.istad.provisioner.service.port.output.ProvisionerRepositoryPort;
import co.istad.provisioner.service.port.output.ProvisioningEventPublisherPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ClusterBillingLifecycleScheduler {

    @Value("${a8s.billing.cluster.due-soon-window:5d}")
    private Duration dueSoonWindow = Duration.ofDays(5);

    @Value("${a8s.billing.cluster.grace-period:3d}")
    private Duration gracePeriod = Duration.ofDays(3);

    @Value("${a8s.billing.cluster.final-warning-after:27d}")
    private Duration finalWarningAfter = Duration.ofDays(27);

    @Value("${a8s.billing.cluster.archive-retention:30d}")
    private Duration archiveRetention = Duration.ofDays(30);

    @Value("${a8s.billing.cluster.period:30d}")
    private Duration billingPeriod = Duration.ofDays(30);

    private final ProvisionerRepositoryPort repositoryPort;
    private final ClusterProvisioningUseCase provisioningUseCase;
    private final ProvisioningEventPublisherPort eventPublisher;

    @Scheduled(cron = "${a8s.billing.cluster.cron:0 30 2 * * *}")
    public void evaluateDedicatedClusters() {
        Instant now = Instant.now();
        for (ProvisionedCluster cluster : repositoryPort.findAllClusters()) {
            evaluateCluster(cluster, now, true);
        }
    }

    public boolean evaluateCluster(ProvisionedCluster cluster, Instant now, boolean executeSideEffects) {
        if ("ADMIN".equalsIgnoreCase(cluster.getOwnerType())
                || "ADMIN_OWNED".equalsIgnoreCase(cluster.getBillingStatus())) {
            return false;
        }
        if (cluster.getPaidUntil() == null || cluster.getStatus() == ProvisionedClusterStatus.DESTROYED) {
            return false;
        }
        String billing = cluster.getBillingStatus() != null
                ? cluster.getBillingStatus().toUpperCase(Locale.ROOT)
                : "ACTIVE";

        if ("TERMINATED".equals(billing)) {
            return false;
        }

        if ("ARCHIVED_SUSPENDED".equals(billing)) {
            if (cluster.getArchivedAt() == null) {
                return false;
            }
            if (now.isAfter(cluster.getArchivedAt().plus(archiveRetention))) {
                cluster.setBillingStatus("TERMINATED");
                cluster.setArchiveSnapshotRef(null);
                cluster.setUpdatedAt(now);
                notifyOnce(cluster, "TERMINATED",
                        "Cluster archive retention ended; backup snapshots have been purged.", now);
                repositoryPort.saveCluster(cluster);
                return true;
            }
            if (now.isAfter(cluster.getArchivedAt().plus(finalWarningAfter))
                    && !"FINAL_PURGE_WARNING".equals(cluster.getLastNotifiedStage())) {
                notifyOnce(cluster, "FINAL_PURGE_WARNING",
                        "Final notice: archived cluster backups will be permanently deleted in 3 days unless renewed.", now);
                repositoryPort.saveCluster(cluster);
                return true;
            }
            return false;
        }

        Instant paidUntil = cluster.getPaidUntil();
        if (now.isAfter(paidUntil)) {
            Instant graceEnd = paidUntil.plus(gracePeriod);
            if (now.isAfter(graceEnd)) {
                String archiveRef = "s3://a8s-archives/clusters/" + cluster.getClusterId() + "/" + now.getEpochSecond();
                cluster.setBillingStatus("ARCHIVED_SUSPENDED");
                cluster.setArchivedAt(now);
                cluster.setArchiveSnapshotRef(archiveRef);
                cluster.setUpdatedAt(now);
                notifyOnce(cluster, "ARCHIVED_SUSPENDED",
                        "Grace period ended. Cluster VMs stopped/destroyed and backups archived for 30 days. Pay to auto-restore.", now);
                repositoryPort.saveCluster(cluster);
                if (executeSideEffects && cluster.getStatus() == ProvisionedClusterStatus.RUNNING) {
                    provisioningUseCase.destroyCluster(cluster.getClusterId());
                }
                return true;
            }
            if (!"PAST_DUE".equals(billing)) {
                cluster.setBillingStatus("PAST_DUE");
                cluster.setUpdatedAt(now);
                notifyOnce(cluster, "PAST_DUE",
                        "Cluster renewal is past due (3-day Grace Period). Pay now to avoid archiving & VM shutdown.", now);
                repositoryPort.saveCluster(cluster);
                return true;
            }
            return false;
        }

        if (!now.isBefore(paidUntil.minus(dueSoonWindow)) && "ACTIVE".equals(billing)) {
            cluster.setBillingStatus("DUE_SOON");
            cluster.setUpdatedAt(now);
            notifyOnce(cluster, "DUE_SOON",
                    "Cluster monthly renewal is due soon (" + paidUntil + "). Renew with Bakong KHQR to avoid interruption.", now);
            repositoryPort.saveCluster(cluster);
            return true;
        }
        return false;
    }

    public ProvisionedCluster renewCluster(UUID clusterId) {
        ProvisionedCluster cluster = repositoryPort.findClusterByClusterId(clusterId)
                .orElseThrow(() -> new IllegalArgumentException("Provisioned cluster not found: " + clusterId));
        Instant now = Instant.now();
        Instant base = (cluster.getPaidUntil() != null && cluster.getPaidUntil().isAfter(now))
                ? cluster.getPaidUntil()
                : now;
        cluster.setPaidUntil(base.plus(billingPeriod));
        cluster.setBillingStatus("ACTIVE");
        cluster.setArchivedAt(null);
        cluster.setLastNotifiedStage(null);
        cluster.setLastBilledAt(now);
        cluster.setUpdatedAt(now);
        return repositoryPort.saveCluster(cluster);
    }

    private void notifyOnce(ProvisionedCluster cluster, String stage, String message, Instant now) {
        if (stage.equals(cluster.getLastNotifiedStage())) {
            return;
        }
        cluster.setLastNotifiedStage(stage);
        cluster.setUpdatedAt(now);
        eventPublisher.publishBillingStageNotification(cluster, stage, message);
    }
}
