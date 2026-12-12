package co.istad.provisioner.domain.model;

import co.istad.provisioner.domain.enums.ClusterEngine;
import co.istad.provisioner.domain.enums.PlacementStrategy;
import co.istad.provisioner.domain.enums.SecurityProfile;
import co.istad.provisioner.domain.enums.TopologyMode;

import java.util.List;
import java.util.Map;

/**
 * High-level user placement intent submitted from Admin or Customer Wizard for preview or provisioning.
 */
public record PlacementPlanRequest(
        TopologyMode topologyMode,
        ClusterEngine clusterEngine,
        PlacementStrategy placementStrategy,
        SecurityProfile securityProfile,
        ClusterSecurityConfig securityConfig,
        int controlPlaneCount,
        int workerCount,
        String selectedProviderCode,
        String selectedMetroGroup,
        String defaultPlanCode,
        List<PlacementTarget> selectedTargets,
        List<ClusterPlacementSpec> customPlacements,
        boolean allowCrossMetroRandom,
        Long randomSeed,
        List<String> publicIpNodes,
        String masterPlanCode,
        String workerPlanCode,
        Map<String, String> nodePlanOverrides
) {
    public PlacementPlanRequest(
            TopologyMode topologyMode,
            ClusterEngine clusterEngine,
            PlacementStrategy placementStrategy,
            SecurityProfile securityProfile,
            ClusterSecurityConfig securityConfig,
            int controlPlaneCount,
            int workerCount,
            String selectedProviderCode,
            String selectedMetroGroup,
            String defaultPlanCode,
            List<PlacementTarget> selectedTargets,
            List<ClusterPlacementSpec> customPlacements,
            boolean allowCrossMetroRandom,
            Long randomSeed
    ) {
        this(
                topologyMode, clusterEngine, placementStrategy, securityProfile, securityConfig,
                controlPlaneCount, workerCount, selectedProviderCode, selectedMetroGroup,
                defaultPlanCode, selectedTargets, customPlacements, allowCrossMetroRandom, randomSeed,
                null, null, null, null
        );
    }

    public PlacementPlanRequest(
            TopologyMode topologyMode,
            ClusterEngine clusterEngine,
            PlacementStrategy placementStrategy,
            SecurityProfile securityProfile,
            ClusterSecurityConfig securityConfig,
            int controlPlaneCount,
            int workerCount,
            String selectedProviderCode,
            String selectedMetroGroup,
            String defaultPlanCode,
            List<PlacementTarget> selectedTargets,
            List<ClusterPlacementSpec> customPlacements,
            boolean allowCrossMetroRandom,
            Long randomSeed,
            List<String> publicIpNodes
    ) {
        this(
                topologyMode, clusterEngine, placementStrategy, securityProfile, securityConfig,
                controlPlaneCount, workerCount, selectedProviderCode, selectedMetroGroup,
                defaultPlanCode, selectedTargets, customPlacements, allowCrossMetroRandom, randomSeed,
                publicIpNodes, null, null, null
        );
    }

    public record PlacementTarget(
            String providerCode,
            String regionCode,
            String zoneCode,
            String planCode
    ) {}
}
