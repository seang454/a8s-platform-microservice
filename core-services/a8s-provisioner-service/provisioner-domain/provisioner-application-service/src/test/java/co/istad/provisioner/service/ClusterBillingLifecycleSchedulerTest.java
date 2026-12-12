package co.istad.provisioner.service;

import co.istad.provisioner.domain.enums.ProvisionedClusterStatus;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.service.port.input.ClusterProvisioningUseCase;
import co.istad.provisioner.service.port.output.ProvisionerRepositoryPort;
import co.istad.provisioner.service.port.output.ProvisioningEventPublisherPort;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ClusterBillingLifecycleSchedulerTest {

    @Test
    void transitionsThroughDueSoonPastDueArchivedFinalWarningAndTerminatedWithSingleNotifications() {
        ProvisionerRepositoryPort repo = Mockito.mock(ProvisionerRepositoryPort.class);
        ClusterProvisioningUseCase provisioningUseCase = Mockito.mock(ClusterProvisioningUseCase.class);
        ProvisioningEventPublisherPort publisher = Mockito.mock(ProvisioningEventPublisherPort.class);
        when(repo.saveCluster(any())).thenAnswer(inv -> inv.getArgument(0));

        ClusterBillingLifecycleScheduler scheduler = new ClusterBillingLifecycleScheduler(repo, provisioningUseCase, publisher);

        Instant now = Instant.parse("2026-12-10T00:00:00Z");
        UUID clusterId = UUID.randomUUID();
        ProvisionedCluster cluster = ProvisionedCluster.builder()
                .id(UUID.randomUUID())
                .clusterId(clusterId)
                .status(ProvisionedClusterStatus.RUNNING)
                .billingStatus("ACTIVE")
                .paidUntil(now.plus(Duration.ofDays(3)))
                .build();

        assertTrue(scheduler.evaluateCluster(cluster, now, true));
        assertEquals("DUE_SOON", cluster.getBillingStatus());
        verify(publisher, times(1)).publishBillingStageNotification(eq(cluster), eq("DUE_SOON"), any());

        assertTrue(scheduler.evaluateCluster(cluster, now.plus(Duration.ofDays(4)), true));
        assertEquals("PAST_DUE", cluster.getBillingStatus());
        verify(publisher, times(1)).publishBillingStageNotification(eq(cluster), eq("PAST_DUE"), any());

        assertTrue(scheduler.evaluateCluster(cluster, now.plus(Duration.ofDays(8)), true));
        assertEquals("ARCHIVED_SUSPENDED", cluster.getBillingStatus());
        assertNotNull(cluster.getArchiveSnapshotRef());
        verify(provisioningUseCase, times(1)).destroyCluster(clusterId);
        verify(publisher, times(1)).publishBillingStageNotification(eq(cluster), eq("ARCHIVED_SUSPENDED"), any());

        // Day 28 after archive (archived at day 8 + 28 = day 36) -> Final 3-day purge warning
        assertTrue(scheduler.evaluateCluster(cluster, now.plus(Duration.ofDays(36)), true));
        assertEquals("FINAL_PURGE_WARNING", cluster.getLastNotifiedStage());
        verify(publisher, times(1)).publishBillingStageNotification(eq(cluster), eq("FINAL_PURGE_WARNING"), any());

        // Day 31 after archive (day 8 + 31 = day 39) -> Terminated
        assertTrue(scheduler.evaluateCluster(cluster, now.plus(Duration.ofDays(39)), true));
        assertEquals("TERMINATED", cluster.getBillingStatus());
        assertNull(cluster.getArchiveSnapshotRef());
        verify(publisher, times(1)).publishBillingStageNotification(eq(cluster), eq("TERMINATED"), any());
    }

    @Test
    void adminOwnedClustersAreNeverExpiredOrArchived() {
        ProvisionerRepositoryPort repo = mock(ProvisionerRepositoryPort.class);
        ClusterProvisioningUseCase provisioning = mock(ClusterProvisioningUseCase.class);
        ProvisioningEventPublisherPort publisher = mock(ProvisioningEventPublisherPort.class);

        ClusterBillingLifecycleScheduler scheduler = new ClusterBillingLifecycleScheduler(repo, provisioning, publisher);

        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        ProvisionedCluster adminCluster = ProvisionedCluster.builder()
                .id(UUID.randomUUID())
                .clusterId(UUID.randomUUID())
                .clusterName("admin-shared-k3s")
                .ownerType("ADMIN")
                .billingStatus("ADMIN_OWNED")
                .paidUntil(null)
                .status(ProvisionedClusterStatus.RUNNING)
                .build();

        assertFalse(scheduler.evaluateCluster(adminCluster, now.plus(Duration.ofDays(365)), true));
        assertEquals("ADMIN_OWNED", adminCluster.getBillingStatus());
        verifyNoInteractions(provisioning, publisher);
    }
}
