package co.istad.workspace.application.service;

import co.istad.workspace.service.port.output.WorkspaceBillingNotificationPort;
import co.istad.workspace.service.port.output.WorkspaceBillingPort;
import co.istad.workspace.service.port.output.WorkspaceBillingPort.WorkspaceBillingRecord;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class WorkspaceBillingLifecycleServiceTest {

    @Test
    void matchesPricingTableLimitsForFreeProAndPremium() {
        WorkspaceBillingPort port = Mockito.mock(WorkspaceBillingPort.class);
        WorkspaceBillingNotificationPort notifyPort = Mockito.mock(WorkspaceBillingNotificationPort.class);
        WorkspaceBillingLifecycleService service = new WorkspaceBillingLifecycleService(port, notifyPort);

        UUID proWsId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(port.findByWorkspaceId(proWsId)).thenReturn(Optional.of(new WorkspaceBillingRecord(
                proWsId, userId, "Pro Workspace", "PRO", "ACTIVE",
                Instant.now(), Instant.now().plusSeconds(864000), null, null, 50
        )));

        Map<String, Object> pro = service.buildEntitlements(proWsId, userId);
        assertEquals("PRO", pro.get("planTier"));
        assertEquals(-1, pro.get("maxProjects"));
        assertEquals(10, pro.get("maxByocClusters"));
        assertEquals(true, pro.get("microserviceDeploymentsAllowed"));
        assertEquals(false, pro.get("haDatabaseAllowed"));
        assertEquals(true, pro.get("canCreateResources"));

        var free = service.limitsForTier("FREE");
        assertEquals(3, free.maxProjects());
        assertEquals(1, free.maxByocClusters());
        assertEquals(4, free.maxCpu());
        assertFalse(free.microserviceDeploymentsAllowed());

        var premium = service.limitsForTier("PREMIUM");
        assertEquals(-1, premium.maxProjects());
        assertEquals(-1, premium.maxByocClusters());
        assertTrue(premium.haDatabaseAllowed());
    }
}
