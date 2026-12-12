package co.istad.provisioner.domain.model;

import co.istad.provisioner.domain.enums.BillingCycle;
import co.istad.provisioner.domain.enums.ClusterEngine;
import co.istad.provisioner.domain.enums.PlacementStrategy;
import co.istad.provisioner.domain.enums.SecurityProfile;
import co.istad.provisioner.domain.enums.TopologyMode;

import java.util.List;
import java.util.UUID;

public record ProvisionClusterSpec(
        UUID clusterId,
        UUID orderId,
        UUID workspaceId,
        String clusterName,
        String providerCode,
        String regionCode,
        String planCode,
        String k8sVersion,
        int nodeCount,
        boolean highAvailability,
        BillingCycle billingCycle,
        String sshPublicKey,
        String agentManifestUrl,
        TopologyMode topologyMode,
        List<ClusterPlacementSpec> placements,
        ClusterEngine clusterEngine,
        PlacementStrategy placementStrategy,
        PlacementPlanRequest placementPlan,
        SecurityProfile securityProfile,
        ClusterSecurityConfig securityConfig,
        String provisionMode,
        String ownerType
) {
    public ProvisionClusterSpec(
            UUID clusterId,
            UUID orderId,
            UUID workspaceId,
            String clusterName,
            String providerCode,
            String regionCode,
            String planCode,
            String k8sVersion,
            int nodeCount,
            boolean highAvailability,
            BillingCycle billingCycle,
            String sshPublicKey,
            String agentManifestUrl,
            TopologyMode topologyMode,
            List<ClusterPlacementSpec> placements,
            ClusterEngine clusterEngine,
            PlacementStrategy placementStrategy,
            PlacementPlanRequest placementPlan,
            SecurityProfile securityProfile,
            ClusterSecurityConfig securityConfig,
            String provisionMode
    ) {
        this(
                clusterId, orderId, workspaceId, clusterName, providerCode, regionCode, planCode,
                k8sVersion, nodeCount, highAvailability, billingCycle, sshPublicKey, agentManifestUrl,
                topologyMode, placements, clusterEngine, placementStrategy, placementPlan,
                securityProfile, securityConfig, provisionMode, null
        );
    }
}
