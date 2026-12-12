package co.istad.provisioner.service;

import co.istad.provisioner.domain.enums.ClusterEngine;
import co.istad.provisioner.domain.enums.DriverType;
import co.istad.provisioner.domain.enums.NodeTierType;
import co.istad.provisioner.domain.enums.PlacementStrategy;
import co.istad.provisioner.domain.enums.ProviderKind;
import co.istad.provisioner.domain.enums.SecurityProfile;
import co.istad.provisioner.domain.enums.TopologyMode;
import co.istad.provisioner.domain.model.CatalogAvailabilityResponse;
import co.istad.provisioner.domain.model.ClusterNodePlan;
import co.istad.provisioner.domain.model.InfraMetro;
import co.istad.provisioner.domain.model.ProviderInstanceType;
import co.istad.provisioner.domain.model.ClusterPlacementSpec;
import co.istad.provisioner.domain.model.InfraProvider;
import co.istad.provisioner.domain.model.InfraRegion;
import co.istad.provisioner.domain.model.PlacementPlanPreview;
import co.istad.provisioner.domain.model.PlacementPlanRequest;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.domain.model.ProvisioningJob;
import co.istad.provisioner.service.port.output.ProvisionerRepositoryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlacementPlannerServiceTest {

    private PlacementPlannerService planner;

    private UUID gcpId;
    private UUID awsId;
    private UUID proxmoxId;

    @BeforeEach
    void setUp() {
        gcpId = UUID.randomUUID();
        awsId = UUID.randomUUID();
        proxmoxId = UUID.randomUUID();

        InfraProvider gcp = InfraProvider.builder()
                .id(gcpId).code("gcp").displayName("Google Cloud").providerKind(ProviderKind.CLOUD)
                .driverType(DriverType.OPENTOFU).modulePath("gcp").enabled(true).build();
        InfraProvider aws = InfraProvider.builder()
                .id(awsId).code("aws").displayName("AWS").providerKind(ProviderKind.CLOUD)
                .driverType(DriverType.OPENTOFU).modulePath("aws").enabled(true).build();
        InfraProvider proxmox = InfraProvider.builder()
                .id(proxmoxId).code("proxmox").displayName("Phnom Penh DC").providerKind(ProviderKind.ON_PREMISE_DC)
                .driverType(DriverType.OPENTOFU).modulePath("proxmox").enabled(true).build();

        InfraRegion gcpSg = InfraRegion.builder()
                .id(UUID.randomUUID()).providerId(gcpId).code("asia-southeast1").displayName("Singapore (GCP)")
                .countryCode("SG").metroGroup("SINGAPORE")
                .zones(List.of("asia-southeast1-a", "asia-southeast1-b", "asia-southeast1-c")).enabled(true).build();
        InfraRegion gcpJp = InfraRegion.builder()
                .id(UUID.randomUUID()).providerId(gcpId).code("asia-northeast1").displayName("Tokyo (GCP)")
                .countryCode("JP").metroGroup("TOKYO")
                .zones(List.of("asia-northeast1-a", "asia-northeast1-b")).enabled(true).build();
        InfraRegion awsSg = InfraRegion.builder()
                .id(UUID.randomUUID()).providerId(awsId).code("ap-southeast-1").displayName("Singapore (AWS)")
                .countryCode("SG").metroGroup("SINGAPORE")
                .zones(List.of("ap-southeast-1a", "ap-southeast-1b")).enabled(true).build();
        InfraRegion pveKh = InfraRegion.builder()
                .id(UUID.randomUUID()).providerId(proxmoxId).code("kh-pnh-dc1").displayName("Phnom Penh DC-1")
                .countryCode("KH").metroGroup("PHNOM_PENH")
                .zones(List.of("kh-pnh-dc1")).enabled(true).build();

        ClusterNodePlan gcpTinyPlan = ClusterNodePlan.builder()
                .id(UUID.randomUUID()).providerId(gcpId).planCode("GCP-1C-1G").displayName("GCP 1C/1G")
                .tierType(NodeTierType.SHARED_CPU).vcpu(1).memoryGb(1).diskGb(15).providerInstanceType("e2-micro")
                .priceHourlyUsd(new BigDecimal("0.0100")).priceMonthlyUsd(new BigDecimal("7.00")).enabled(true).build();
        ClusterNodePlan gcpLargePlan = ClusterNodePlan.builder()
                .id(UUID.randomUUID()).providerId(gcpId).planCode("GCP-4C-8G").displayName("GCP 4C/8G")
                .tierType(NodeTierType.SHARED_CPU).vcpu(4).memoryGb(8).diskGb(80).providerInstanceType("e2-standard-4")
                .priceHourlyUsd(new BigDecimal("0.1400")).priceMonthlyUsd(new BigDecimal("98.00")).enabled(true).build();
        ClusterNodePlan gcpPlan = ClusterNodePlan.builder()
                .id(UUID.randomUUID()).providerId(gcpId).planCode("GCP-2C-4G").displayName("GCP 2C/4G")
                .tierType(NodeTierType.SHARED_CPU).vcpu(2).memoryGb(4).diskGb(50).providerInstanceType("e2-medium")
                .priceHourlyUsd(new BigDecimal("0.0700")).priceMonthlyUsd(new BigDecimal("49.00")).enabled(true).build();
        ClusterNodePlan awsPlan = ClusterNodePlan.builder()
                .id(UUID.randomUUID()).providerId(awsId).planCode("AWS-2C-4G").displayName("AWS 2C/4G")
                .tierType(NodeTierType.SHARED_CPU).vcpu(2).memoryGb(4).diskGb(50).providerInstanceType("t3.medium")
                .priceHourlyUsd(new BigDecimal("0.0600")).priceMonthlyUsd(new BigDecimal("42.00")).enabled(true).build();
        ClusterNodePlan pvePlan = ClusterNodePlan.builder()
                .id(UUID.randomUUID()).providerId(proxmoxId).planCode("PVE-2C-4G").displayName("Proxmox 2C/4G")
                .tierType(NodeTierType.DEDICATED_CPU).vcpu(2).memoryGb(4).diskGb(50).providerInstanceType("pve-2c-4g")
                .priceHourlyUsd(new BigDecimal("0.0300")).priceMonthlyUsd(new BigDecimal("20.00")).enabled(true).build();

        List<InfraProvider> providers = List.of(gcp, aws, proxmox);
        List<InfraRegion> regions = List.of(gcpSg, gcpJp, awsSg, pveKh);
        List<ClusterNodePlan> plans = List.of(gcpPlan, awsPlan, pvePlan, gcpTinyPlan, gcpLargePlan);

        ProvisionerRepositoryPort stubRepo = new ProvisionerRepositoryPort() {
            @Override public InfraProvider saveProvider(InfraProvider p) { return p; }
            @Override public Optional<InfraProvider> findProviderById(UUID id) { return providers.stream().filter(p -> p.getId().equals(id)).findFirst(); }
            @Override public Optional<InfraProvider> findProviderByCode(String code) { return providers.stream().filter(p -> p.getCode().equalsIgnoreCase(code)).findFirst(); }
            @Override public List<InfraProvider> findAllProviders(boolean onlyEnabled) { return providers; }
            @Override public void deleteProviderById(UUID id) {}
            @Override public InfraRegion saveRegion(InfraRegion r) { return r; }
            @Override public Optional<InfraRegion> findRegionById(UUID id) { return regions.stream().filter(r -> r.getId().equals(id)).findFirst(); }
            @Override public Optional<InfraRegion> findRegionByProviderAndCode(UUID pid, String code) { return regions.stream().filter(r -> r.getProviderId().equals(pid) && r.getCode().equalsIgnoreCase(code)).findFirst(); }
            @Override public List<InfraRegion> findRegionsByProvider(UUID pid, boolean onlyEnabled) { return regions.stream().filter(r -> r.getProviderId().equals(pid)).toList(); }
            @Override public void deleteRegionById(UUID id) {}
            @Override public ClusterNodePlan saveNodePlan(ClusterNodePlan p) { return p; }
            @Override public Optional<ClusterNodePlan> findNodePlanById(UUID id) { return plans.stream().filter(p -> p.getId().equals(id)).findFirst(); }
            @Override public Optional<ClusterNodePlan> findNodePlanByCode(String code) { return plans.stream().filter(p -> p.getPlanCode().equalsIgnoreCase(code)).findFirst(); }
            @Override public List<ClusterNodePlan> findNodePlans(UUID pid, boolean onlyEnabled) { return pid == null ? plans : plans.stream().filter(p -> p.getProviderId().equals(pid)).toList(); }
            @Override public void deleteNodePlanById(UUID id) {}
            @Override public ProvisionedCluster saveCluster(ProvisionedCluster c) { return c; }
            @Override public Optional<ProvisionedCluster> findClusterByClusterId(UUID cid) { return Optional.empty(); }
            @Override public List<ProvisionedCluster> findAllClusters() { return List.of(); }
            @Override public List<ProvisionedCluster> findClustersByWorkspaceId(UUID wid) { return List.of(); }
            @Override public void deleteClusterByClusterId(UUID cid) {}
            @Override public ProvisioningJob saveJob(ProvisioningJob j) { return j; }
            @Override public List<ProvisioningJob> findJobsByProvisionedClusterId(UUID pcid) { return List.of(); }
            @Override public void deleteJobsByProvisionedClusterId(UUID pcid) {}
            @Override public ProviderInstanceType saveInstanceType(ProviderInstanceType t) { return t; }
            @Override public List<ProviderInstanceType> findInstanceTypes(UUID pid) { return List.of(); }
            @Override public void deleteInstanceTypeById(UUID id) {}
            @Override public InfraMetro saveMetro(InfraMetro metro) { return metro; }
            @Override public Optional<InfraMetro> findMetroByCode(String code) { return Optional.empty(); }
            @Override public List<InfraMetro> findAllMetros() { return List.of(); }
            @Override public void deleteMetroById(UUID id) {}
        };

        planner = new PlacementPlannerService(stubRepo);
    }

    @Test
    void catalogAvailabilityGroupsMetrosAndMarksHybridCapable() {
        CatalogAvailabilityResponse resp = planner.getCatalogAvailability();
        assertEquals(3, resp.providers().size());
        CatalogAvailabilityResponse.MetroAvailability sg = resp.metros().stream()
                .filter(m -> "SINGAPORE".equals(m.metroGroup())).findFirst().orElseThrow();
        assertTrue(sg.hybridCapable());
        assertEquals(2, sg.providerCount());
        assertEquals(5, sg.totalZones());
    }

    @Test
    void singleSameZoneSkipsWireGuardAndColocatesAllNodes() {
        PlacementPlanPreview preview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.SINGLE, ClusterEngine.K3S, PlacementStrategy.SAME_REGION_OR_ZONE,
                SecurityProfile.DEV, null, 1, 2, "gcp", null, "GCP-2C-4G",
                List.of(new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-b", "GCP-2C-4G")),
                null, false, 42L
        ));
        assertFalse(preview.wireguardRequired());
        assertEquals(1, preview.totalControlPlanes());
        assertEquals(2, preview.totalWorkers());
        assertEquals(1, preview.placements().size());
        assertTrue(preview.nodes().stream().allMatch(n -> "asia-southeast1-b".equals(n.zoneCode())));
    }

    @Test
    void hybridSameMetroMixesMultipleCloudsWithWireGuard() {
        PlacementPlanPreview preview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.HYBRID, ClusterEngine.K8S, PlacementStrategy.SAME_REGION_OR_ZONE,
                SecurityProfile.ENTERPRISE, null, 3, 2, null, "SINGAPORE", null,
                null, null, false, 42L
        ));
        assertTrue(preview.wireguardRequired());
        assertTrue(preview.resolvedSecurity().privateApiServer());
        assertTrue(preview.resolvedSecurity().wireguardPresharedKey());
        assertTrue(preview.resolvedSecurity().secretsEncryption());
        assertTrue(preview.resolvedSecurity().localhostApiLoadBalancer());
        long distinctProviders = preview.nodes().stream().map(PlacementPlanPreview.ResolvedNodePreview::providerCode).distinct().count();
        assertEquals(2, distinctProviders);
        assertTrue(preview.nodes().stream().allMatch(n -> "SINGAPORE".equals(n.metroGroup())));
    }

    @Test
    void singleSpreadAcrossZonesPlacesOneNodePerZone() {
        PlacementPlanPreview preview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.SINGLE, ClusterEngine.K3S, PlacementStrategy.SPREAD_ACROSS_ZONES,
                SecurityProfile.PRODUCTION_HA, null, 3, 0, "gcp", null, "GCP-2C-4G",
                List.of(
                        new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-a", "GCP-2C-4G"),
                        new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-b", "GCP-2C-4G"),
                        new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-c", "GCP-2C-4G")
                ),
                null, false, 42L
        ));
        assertFalse(preview.wireguardRequired());
        assertEquals(3, preview.nodes().stream().map(PlacementPlanPreview.ResolvedNodePreview::zoneCode).distinct().count());
    }

    @Test
    void customSplitMixesCloudMastersAndOnPremWorkers() {
        PlacementPlanPreview preview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.HYBRID, ClusterEngine.K3S, PlacementStrategy.CUSTOM_SPLIT,
                SecurityProfile.PRODUCTION_HA, null, 0, 0, null, null, null, null,
                List.of(
                        new ClusterPlacementSpec("gcp", "asia-southeast1", "asia-southeast1-a", "GCP-2C-4G", 2, 0, Map.of()),
                        new ClusterPlacementSpec("aws", "ap-southeast-1", "ap-southeast-1a", "AWS-2C-4G", 1, 0, Map.of()),
                        new ClusterPlacementSpec("proxmox", "kh-pnh-dc1", "kh-pnh-dc1", "PVE-2C-4G", 0, 2, Map.of())
                ),
                false, 42L
        ));
        assertTrue(preview.wireguardRequired());
        assertEquals(3, preview.totalControlPlanes());
        assertEquals(2, preview.totalWorkers());
        assertEquals(3, preview.nodes().stream().map(PlacementPlanPreview.ResolvedNodePreview::providerCode).distinct().count());
        assertEquals(new BigDecimal("180.00"), preview.estimatedMonthlyUsd());
    }

    @Test
    void hybridRandomBalancedGuaranteesAtLeastTwoProvidersAndLowLatencyMasters() {
        PlacementPlanPreview preview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.HYBRID, ClusterEngine.K3S, PlacementStrategy.RANDOM_BALANCED,
                SecurityProfile.PRODUCTION_HA, null, 3, 2, null, null, null, null, null, false, 12345L
        ));
        assertTrue(preview.wireguardRequired());
        long distinctProviders = preview.nodes().stream().map(PlacementPlanPreview.ResolvedNodePreview::providerCode).distinct().count();
        assertTrue(distinctProviders >= 2);
        long cpMetros = preview.nodes().stream()
                .filter(n -> "control_plane".equals(n.role()))
                .map(PlacementPlanPreview.ResolvedNodePreview::metroGroup).distinct().count();
        assertEquals(1, cpMetros);
    }

    @Test
    void singleCrossRegionAutoEnablesWireGuardAndWarns() {
        PlacementPlanPreview preview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.SINGLE, ClusterEngine.K3S, PlacementStrategy.SPREAD_ACROSS_ZONES,
                SecurityProfile.DEV, null, 2, 0, "gcp", null, "GCP-2C-4G",
                List.of(
                        new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-a", "GCP-2C-4G"),
                        new PlacementPlanRequest.PlacementTarget("gcp", "asia-northeast1", "asia-northeast1-a", "GCP-2C-4G")
                ),
                null, false, 42L
        ));
        assertTrue(preview.wireguardRequired());
        assertTrue(preview.warnings().stream().anyMatch(w -> w.contains("Even control-plane count")));
        assertTrue(preview.warnings().stream().anyMatch(w -> w.contains("WireGuard overlay mesh")));
        assertNotNull(preview.quorum());
        assertEquals(2, preview.quorum().totalMasters());
        assertEquals(1, preview.quorum().votingNodes());
        assertEquals(1, preview.quorum().statelessControlPlanes());
        assertEquals(1, preview.quorum().quorumRequired());
        assertEquals(0, preview.quorum().faultTolerance());
        assertEquals("SUBOPTIMAL_EVEN", preview.quorum().status());
        assertFalse(preview.quorum().haCapable());
    }

    @Test
    void quorumCalculationMatchesSmartOddEtcdTableForOneThroughSevenMasters() {
        int[][] expected = {
                // { totalMasters, oddEtcdVoters, statelessApiMasters, quorumRequired, faultTolerance }
                {1, 1, 0, 1, 0},
                {2, 1, 1, 1, 0},
                {3, 3, 0, 2, 1},
                {4, 3, 1, 2, 1},
                {5, 5, 0, 3, 2},
                {6, 5, 1, 3, 2},
                {7, 7, 0, 4, 3}
        };
        for (int[] row : expected) {
            int n = row[0];
            PlacementPlanPreview.QuorumInfo q = PlacementPlanPreview.QuorumInfo.calculate(n);
            assertEquals(n, q.totalMasters(), "totalMasters for N=" + n);
            assertEquals(row[1], q.votingNodes(), "votingNodes for N=" + n);
            assertEquals(row[2], q.statelessControlPlanes(), "statelessControlPlanes for N=" + n);
            assertEquals(row[3], q.quorumRequired(), "quorumRequired for N=" + n);
            assertEquals(row[4], q.faultTolerance(), "faultTolerance for N=" + n);
            if (n == 1) {
                assertEquals("SINGLE_NODE", q.status());
                assertFalse(q.haCapable());
            } else if (n % 2 == 0) {
                assertEquals("SUBOPTIMAL_EVEN", q.status());
                assertEquals(row[4] >= 1, q.haCapable());
            } else {
                assertEquals("OPTIMAL_HA", q.status());
                assertTrue(q.haCapable());
            }
        }
    }

    @Test
    void nonBlockingPlanBuildSucceedsForEvenAndSingleMasterCounts() {
        for (int masters : List.of(1, 2, 4, 6)) {
            PlacementPlanPreview preview = planner.buildPlacementPlan(new PlacementPlanRequest(
                    TopologyMode.SINGLE, ClusterEngine.K3S, PlacementStrategy.SAME_REGION_OR_ZONE,
                    SecurityProfile.PRODUCTION_HA, null, masters, 2, "gcp", null, "GCP-2C-4G",
                    List.of(new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-a", "GCP-2C-4G")),
                    null, false, 42L
            ));
            assertEquals(masters, preview.totalControlPlanes());
            assertEquals(2, preview.totalWorkers());
            assertNotNull(preview.quorum());
            int expectedVoters = (masters % 2 == 1) ? masters : Math.max(1, masters - 1);
            int expectedQuorum = (expectedVoters / 2) + 1;
            assertEquals(masters, preview.quorum().totalMasters());
            assertEquals(expectedVoters, preview.quorum().votingNodes());
            assertEquals(masters - expectedVoters, preview.quorum().statelessControlPlanes());
            assertEquals(expectedQuorum, preview.quorum().quorumRequired());
            assertEquals(expectedVoters - expectedQuorum, preview.quorum().faultTolerance());
        }
    }

    @Test
    void rejectsClusterNodesBelowMinimumKubernetesResources() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                planner.buildPlacementPlan(new PlacementPlanRequest(
                        TopologyMode.SINGLE, ClusterEngine.K3S, PlacementStrategy.SAME_REGION_OR_ZONE,
                        SecurityProfile.DEV, null, 1, 1, "gcp", null, "GCP-1C-1G",
                        List.of(new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-a", "GCP-1C-1G")),
                        null, false, 42L
                ))
        );
        assertTrue(ex.getMessage().contains("below Kubernetes minimum"));
    }

    @Test
    void addsTightCapacityWarningForSingleSmallNodeCluster() {
        PlacementPlanPreview preview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.SINGLE, ClusterEngine.K3S, PlacementStrategy.SAME_REGION_OR_ZONE,
                SecurityProfile.DEV, null, 1, 0, "gcp", null, "GCP-2C-4G",
                List.of(new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-a", "GCP-2C-4G")),
                null, false, 42L
        ));
        assertTrue(preview.warnings().stream().anyMatch(w -> w.contains("Tight cluster capacity")));
    }

    @Test
    void defaultsToMaster01PublicIpFreeAndChargesForExtraPublicIps() {
        PlacementPlanPreview defaultPreview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.SINGLE, ClusterEngine.K3S, PlacementStrategy.SAME_REGION_OR_ZONE,
                SecurityProfile.DEV, null, 1, 2, "gcp", null, "GCP-2C-4G",
                List.of(new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-a", "GCP-2C-4G")),
                null, false, 42L
        ));
        assertEquals(0, defaultPreview.extraPublicIpCount());
        assertEquals(0, new BigDecimal("0.00").compareTo(defaultPreview.publicIpMonthlyUsd()));
        assertTrue(defaultPreview.nodes().stream().filter(n -> "master01".equals(n.nodeName())).findFirst().orElseThrow().publicIpEnabled());
        assertFalse(defaultPreview.nodes().stream().filter(n -> "worker01".equals(n.nodeName())).findFirst().orElseThrow().publicIpEnabled());

        PlacementPlanPreview extraPreview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.SINGLE, ClusterEngine.K3S, PlacementStrategy.SAME_REGION_OR_ZONE,
                SecurityProfile.DEV, null, 1, 2, "gcp", null, "GCP-2C-4G",
                List.of(new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-a", "GCP-2C-4G")),
                null, false, 42L,
                List.of("master01", "worker01", "worker02")
        ));
        assertEquals(2, extraPreview.extraPublicIpCount());
        assertEquals(0, new BigDecimal("0.0200").compareTo(extraPreview.publicIpHourlyUsd()));
        assertEquals(0, new BigDecimal("10.00").compareTo(extraPreview.publicIpMonthlyUsd()));
        assertEquals(0, defaultPreview.estimatedMonthlyUsd().add(new BigDecimal("10.00")).compareTo(extraPreview.estimatedMonthlyUsd()));
    }

    @Test
    void supportsSplitRoleAndPerNodePlanOverrides() {
        PlacementPlanPreview splitPreview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.SINGLE, ClusterEngine.K3S, PlacementStrategy.SAME_REGION_OR_ZONE,
                SecurityProfile.DEV, null, 1, 2, "gcp", null, "GCP-2C-4G",
                List.of(new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-a", "GCP-2C-4G")),
                null, false, 42L,
                List.of("master01"), "GCP-2C-4G", "GCP-4C-8G", null
        ));
        assertEquals("GCP-2C-4G", splitPreview.nodes().stream().filter(n -> "master01".equals(n.nodeName())).findFirst().orElseThrow().planCode());
        assertEquals("GCP-4C-8G", splitPreview.nodes().stream().filter(n -> "worker01".equals(n.nodeName())).findFirst().orElseThrow().planCode());
        assertEquals("GCP-4C-8G", splitPreview.nodes().stream().filter(n -> "worker02".equals(n.nodeName())).findFirst().orElseThrow().planCode());
        assertEquals(0, new BigDecimal("245.00").compareTo(splitPreview.estimatedMonthlyUsd()));

        PlacementPlanPreview perNodePreview = planner.buildPlacementPlan(new PlacementPlanRequest(
                TopologyMode.SINGLE, ClusterEngine.K3S, PlacementStrategy.SAME_REGION_OR_ZONE,
                SecurityProfile.DEV, null, 1, 2, "gcp", null, "GCP-2C-4G",
                List.of(new PlacementPlanRequest.PlacementTarget("gcp", "asia-southeast1", "asia-southeast1-a", "GCP-2C-4G")),
                null, false, 42L,
                List.of("master01"), null, null, Map.of("worker02", "GCP-4C-8G")
        ));
        assertEquals("GCP-2C-4G", perNodePreview.nodes().stream().filter(n -> "master01".equals(n.nodeName())).findFirst().orElseThrow().planCode());
        assertEquals("GCP-2C-4G", perNodePreview.nodes().stream().filter(n -> "worker01".equals(n.nodeName())).findFirst().orElseThrow().planCode());
        assertEquals("GCP-4C-8G", perNodePreview.nodes().stream().filter(n -> "worker02".equals(n.nodeName())).findFirst().orElseThrow().planCode());
        assertEquals(0, new BigDecimal("196.00").compareTo(perNodePreview.estimatedMonthlyUsd()));
    }
}
