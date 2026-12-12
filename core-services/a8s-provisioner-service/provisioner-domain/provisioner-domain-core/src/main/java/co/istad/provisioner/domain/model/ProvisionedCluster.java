package co.istad.provisioner.domain.model;

import co.istad.provisioner.domain.enums.BillingCycle;
import co.istad.provisioner.domain.enums.ProvisionedClusterStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProvisionedCluster {
    private UUID id;
    private UUID clusterId;
    private UUID orderId;
    private UUID workspaceId;
    private UUID providerId;
    private UUID regionId;
    private UUID nodePlanId;
    private String clusterName;
    private String k8sVersion;
    private String topologyMode;
    private String clusterEngine;
    private String securityProfile;
    private String provisionMode;
    private String ownerType;
    private String encryptedSshPrivateKey;
    private int nodeCount;
    private boolean highAvailability;
    private BillingCycle billingCycle;
    private ProvisionedClusterStatus status;
    private String tfStateWorkspace;
    private List<Map<String, Object>> provisionedNodes;
    private Instant lastBilledAt;
    private String billingStatus;
    private Instant paidUntil;
    private Instant archivedAt;
    private String archiveSnapshotRef;
    private String lastNotifiedStage;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant destroyedAt;
}
