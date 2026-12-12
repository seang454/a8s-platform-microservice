package co.istad.provisioner.service;

import co.istad.provisioner.domain.enums.ClusterEngine;
import co.istad.provisioner.domain.enums.PlacementStrategy;
import co.istad.provisioner.domain.enums.SecurityProfile;
import co.istad.provisioner.domain.enums.TopologyMode;
import co.istad.provisioner.domain.model.CatalogAvailabilityResponse;
import co.istad.provisioner.domain.model.ClusterNodePlan;
import co.istad.provisioner.domain.model.ClusterPlacementSpec;
import co.istad.provisioner.domain.model.ClusterSecurityConfig;
import co.istad.provisioner.domain.model.InfraMetro;
import co.istad.provisioner.domain.model.InfraProvider;
import co.istad.provisioner.domain.model.InfraRegion;
import co.istad.provisioner.domain.model.PlacementPlanPreview;
import co.istad.provisioner.domain.model.PlacementPlanRequest;
import co.istad.provisioner.service.port.input.PlacementPlannerUseCase;
import co.istad.provisioner.service.port.output.ProvisionerRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PlacementPlannerService implements PlacementPlannerUseCase {

    private final ProvisionerRepositoryPort repositoryPort;

    private BigDecimal extraPublicIpHourlyUsd = new BigDecimal("0.0100");
    private BigDecimal extraPublicIpMonthlyUsd = new BigDecimal("5.00");

    @Value("${a8s.provisioner.extra-public-ip-hourly-usd:0.0100}")
    public void setExtraPublicIpHourlyUsd(BigDecimal extraPublicIpHourlyUsd) {
        if (extraPublicIpHourlyUsd != null) this.extraPublicIpHourlyUsd = extraPublicIpHourlyUsd;
    }

    @Value("${a8s.provisioner.extra-public-ip-monthly-usd:5.00}")
    public void setExtraPublicIpMonthlyUsd(BigDecimal extraPublicIpMonthlyUsd) {
        if (extraPublicIpMonthlyUsd != null) this.extraPublicIpMonthlyUsd = extraPublicIpMonthlyUsd;
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogAvailabilityResponse getCatalogAvailability() {
        List<InfraProvider> providers = repositoryPort.findAllProviders(true);
        List<ClusterNodePlan> allPlans = repositoryPort.findNodePlans(null, true);

        Map<UUID, List<ClusterNodePlan>> plansByProvider = new LinkedHashMap<>();
        for (ClusterNodePlan p : allPlans) {
            plansByProvider.computeIfAbsent(p.getProviderId(), k -> new ArrayList<>()).add(p);
        }

        List<CatalogAvailabilityResponse.ProviderAvailability> providerList = new ArrayList<>();
        Map<String, List<CatalogAvailabilityResponse.MetroProviderRegion>> metroMap = new LinkedHashMap<>();

        for (InfraProvider provider : providers) {
            List<InfraRegion> regions = repositoryPort.findRegionsByProvider(provider.getId(), true);
            List<ClusterNodePlan> pPlans = plansByProvider.getOrDefault(provider.getId(), List.of());

            List<CatalogAvailabilityResponse.RegionOption> regionOptions = new ArrayList<>();
            for (InfraRegion r : regions) {
                String metro = resolveMetro(r);
                List<String> zones = resolveZones(r);
                regionOptions.add(new CatalogAvailabilityResponse.RegionOption(
                        r.getId(), r.getCode(), r.getDisplayName(), r.getCountryCode(), metro, zones
                ));

                metroMap.computeIfAbsent(metro, k -> new ArrayList<>()).add(
                        new CatalogAvailabilityResponse.MetroProviderRegion(
                                provider.getId(),
                                provider.getCode(),
                                provider.getDisplayName(),
                                provider.getProviderKind().name(),
                                provider.getModulePath(),
                                r.getId(),
                                r.getCode(),
                                r.getDisplayName(),
                                r.getCountryCode(),
                                zones,
                                pPlans
                        )
                );
            }

            providerList.add(new CatalogAvailabilityResponse.ProviderAvailability(
                    provider.getId(),
                    provider.getCode(),
                    provider.getDisplayName(),
                    provider.getProviderKind().name(),
                    provider.getDriverType().name(),
                    provider.getModulePath(),
                    regionOptions,
                    pPlans
            ));
        }

        Map<String, String> metroDisplayByCode = new LinkedHashMap<>();
        for (InfraMetro m : repositoryPort.findAllMetros()) {
            if (m.getCode() != null && m.getDisplayName() != null) {
                metroDisplayByCode.put(m.getCode().toUpperCase(Locale.ROOT), m.getDisplayName());
            }
        }

        List<CatalogAvailabilityResponse.MetroAvailability> metros = new ArrayList<>();
        for (Map.Entry<String, List<CatalogAvailabilityResponse.MetroProviderRegion>> entry : metroMap.entrySet()) {
            String metroCode = entry.getKey();
            List<CatalogAvailabilityResponse.MetroProviderRegion> entries = entry.getValue();
            long distinctProviders = entries.stream().map(CatalogAvailabilityResponse.MetroProviderRegion::providerId).distinct().count();
            int totalZones = entries.stream().mapToInt(e -> e.zones().size()).sum();
            String displayName = metroDisplayByCode.getOrDefault(metroCode.toUpperCase(Locale.ROOT), formatMetroDisplayName(metroCode));
            metros.add(new CatalogAvailabilityResponse.MetroAvailability(
                    metroCode,
                    displayName,
                    (int) distinctProviders,
                    totalZones,
                    distinctProviders >= 2,
                    entries
            ));
        }
        metros.sort(Comparator.comparingInt(CatalogAvailabilityResponse.MetroAvailability::providerCount).reversed()
                .thenComparing(CatalogAvailabilityResponse.MetroAvailability::metroGroup));

        return new CatalogAvailabilityResponse(metros, providerList);
    }

    @Override
    @Transactional(readOnly = true)
    public PlacementPlanPreview buildPlacementPlan(PlacementPlanRequest req) {
        TopologyMode mode = req.topologyMode() != null ? req.topologyMode() : TopologyMode.SINGLE;
        ClusterEngine engine = req.clusterEngine() != null ? req.clusterEngine() : ClusterEngine.K3S;
        PlacementStrategy strategy = req.placementStrategy() != null ? req.placementStrategy() : PlacementStrategy.SAME_REGION_OR_ZONE;
        int cpCount = Math.max(1, req.controlPlaneCount());
        int wkCount = Math.max(0, req.workerCount());

        CatalogAvailabilityResponse catalog = getCatalogAvailability();
        if (catalog.providers().isEmpty()) {
            throw new IllegalArgumentException("No enabled infrastructure providers found in catalog.");
        }

        Map<String, CatalogAvailabilityResponse.ProviderAvailability> providerByCode = new LinkedHashMap<>();
        Map<String, ClusterNodePlan> planByCode = new LinkedHashMap<>();
        for (CatalogAvailabilityResponse.ProviderAvailability p : catalog.providers()) {
            providerByCode.put(p.providerCode().toLowerCase(Locale.ROOT), p);
            for (ClusterNodePlan plan : p.plans()) {
                planByCode.put(plan.getPlanCode().toLowerCase(Locale.ROOT), plan);
            }
        }

        List<String> warnings = new ArrayList<>();
        List<ZoneSlot> allSlots = flattenAllSlots(catalog, req.defaultPlanCode(), planByCode);
        if (allSlots.isEmpty()) {
            throw new IllegalArgumentException("No enabled regions/zones available in catalog.");
        }

        List<AssignedNode> assigned = switch (strategy) {
            case CUSTOM_SPLIT -> resolveCustomSplit(req, providerByCode, planByCode, allSlots, warnings);
            case SPREAD_ACROSS_ZONES -> resolveSpreadAcrossZones(req, mode, cpCount, wkCount, providerByCode, planByCode, allSlots, warnings);
            case RANDOM_BALANCED -> resolveRandomBalanced(req, mode, cpCount, wkCount, allSlots, warnings);
            case SAME_REGION_OR_ZONE -> resolveSameRegionOrZone(req, mode, cpCount, wkCount, providerByCode, planByCode, allSlots, warnings);
        };

        int actualCp = (int) assigned.stream().filter(a -> "control_plane".equals(a.role)).count();
        int actualWk = (int) assigned.stream().filter(a -> "worker".equals(a.role)).count();

        Set<String> distinctProviders = new LinkedHashSet<>();
        Set<String> distinctRegions = new LinkedHashSet<>();
        Set<String> cpMetros = new LinkedHashSet<>();
        for (AssignedNode n : assigned) {
            distinctProviders.add(n.slot.providerCode);
            distinctRegions.add(n.slot.providerCode + ":" + n.slot.regionCode);
            if ("control_plane".equals(n.role)) {
                cpMetros.add(n.slot.metroGroup);
            }
        }

        boolean wireguardRequired = mode == TopologyMode.HYBRID
                || distinctProviders.size() > 1
                || distinctRegions.size() > 1;

        if (mode == TopologyMode.SINGLE && distinctRegions.size() > 1) {
            warnings.add("Single-cloud nodes span " + distinctRegions.size() + " regions — WireGuard overlay mesh was automatically enabled for cross-region routing.");
        }
        if (mode == TopologyMode.HYBRID && distinctProviders.size() < 2) {
            warnings.add("Hybrid mode requires at least 2 distinct enabled providers/regions for true multi-cloud fault isolation; only 1 provider matched your filter.");
        }
        if (actualCp == 2 || (actualCp > 1 && actualCp % 2 == 0)) {
            int oddEtcd = Math.max(1, actualCp - 1);
            warnings.add("Even control-plane count (" + actualCp + "): A8S automatically runs " + oddEtcd
                    + " odd etcd voter(s) + 1 stateless API Master (" + String.format("master%02d", actualCp)
                    + ") to avoid split-brain ties. Recommend " + (actualCp + 1) + " masters for higher fault tolerance.");
        }
        if (cpMetros.size() > 1) {
            warnings.add("Control-plane masters span multiple metros (" + String.join(", ", cpMetros) + "). Keep masters in the same metro (<50ms RTT) for optimal etcd quorum stability.");
        }

        ClusterSecurityConfig baseSec = req.securityConfig() != null
                ? req.securityConfig()
                : new ClusterSecurityConfig(req.securityProfile(), null, null, null, null, null, null, null, null);
        ClusterSecurityConfig resolvedSec = baseSec.resolveWithDefaults(actualCp >= 3, wireguardRequired);

        if ((resolvedSec.profile() == SecurityProfile.PRODUCTION_HA || resolvedSec.profile() == SecurityProfile.ENTERPRISE) && actualCp < 3) {
            warnings.add(resolvedSec.profile().name() + " profile recommends 3 control-plane masters for full etcd quorum HA (currently " + actualCp + ").");
        }

        assigned = applyNodePlanOverrides(assigned, req, providerByCode);
        validateAndWarnCapacity(engine, actualCp, actualWk, assigned, warnings);

        // Build per-node preview + aggregated ClusterPlacementSpecs (grouped by provider + region + zone + plan)
        List<PlacementPlanPreview.ResolvedNodePreview> nodePreviews = new ArrayList<>();
        Map<String, PlacementAccumulator> accMap = new LinkedHashMap<>();

        BigDecimal totalHourly = BigDecimal.ZERO;
        BigDecimal totalMonthly = BigDecimal.ZERO;
        int cpIdx = 0;
        int wkIdx = 0;

        Set<String> enabledPublicIpSet = new LinkedHashSet<>();
        if (req.publicIpNodes() != null) {
            for (String node : req.publicIpNodes()) {
                if (node != null && !node.isBlank()) {
                    enabledPublicIpSet.add(node.trim().toLowerCase(Locale.ROOT));
                }
            }
        } else {
            // Default: only master01 has a Public IP enabled (1st Public IP included free)
            enabledPublicIpSet.add("master01");
        }
        int enabledPublicIpCount = 0;

        for (AssignedNode n : assigned) {
            String nodeName = "control_plane".equals(n.role)
                    ? String.format("master%02d", ++cpIdx)
                    : String.format("worker%02d", ++wkIdx);

            boolean publicIpEnabled = enabledPublicIpSet.contains(nodeName);
            if (publicIpEnabled) {
                enabledPublicIpCount++;
            }

            BigDecimal nodeHourly = n.slot.plan != null && n.slot.plan.getPriceHourlyUsd() != null
                    ? n.slot.plan.getPriceHourlyUsd() : BigDecimal.ZERO;
            BigDecimal nodeMonthly = n.slot.plan != null && n.slot.plan.getPriceMonthlyUsd() != null
                    ? n.slot.plan.getPriceMonthlyUsd() : BigDecimal.ZERO;

            totalHourly = totalHourly.add(nodeHourly);
            totalMonthly = totalMonthly.add(nodeMonthly);

            nodePreviews.add(new PlacementPlanPreview.ResolvedNodePreview(
                    nodeName,
                    n.role,
                    n.slot.providerCode,
                    n.slot.providerDisplayName,
                    n.slot.providerKind,
                    n.slot.metroGroup,
                    n.slot.regionCode,
                    n.slot.zoneCode,
                    n.slot.plan != null ? n.slot.plan.getPlanCode() : "default",
                    n.slot.plan != null ? n.slot.plan.getProviderInstanceType() : "e2-medium",
                    publicIpEnabled,
                    nodeHourly.setScale(4, RoundingMode.HALF_UP),
                    nodeMonthly.setScale(2, RoundingMode.HALF_UP)
            ));

            String key = n.slot.providerCode + "|" + n.slot.regionCode + "|" + n.slot.zoneCode + "|"
                    + (n.slot.plan != null ? n.slot.plan.getPlanCode() : "");
            PlacementAccumulator acc = accMap.computeIfAbsent(key, k -> new PlacementAccumulator(n.slot));
            if ("control_plane".equals(n.role)) acc.cpCount++;
            else acc.wkCount++;
        }

        int extraPublicIpCount = Math.max(0, enabledPublicIpCount - 1);
        BigDecimal publicIpHourlyUsd = extraPublicIpHourlyUsd
                .multiply(BigDecimal.valueOf(extraPublicIpCount))
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal publicIpMonthlyUsd = extraPublicIpMonthlyUsd
                .multiply(BigDecimal.valueOf(extraPublicIpCount))
                .setScale(2, RoundingMode.HALF_UP);
        totalHourly = totalHourly.add(publicIpHourlyUsd);
        totalMonthly = totalMonthly.add(publicIpMonthlyUsd);

        List<ClusterPlacementSpec> placements = accMap.values().stream()
                .map(acc -> new ClusterPlacementSpec(
                        acc.slot.providerCode,
                        acc.slot.regionCode,
                        acc.slot.zoneCode,
                        acc.slot.plan != null ? acc.slot.plan.getPlanCode() : null,
                        acc.cpCount,
                        acc.wkCount,
                        Map.of("zones", List.of(acc.slot.zoneCode))
                ))
                .toList();

        return new PlacementPlanPreview(
                mode,
                engine,
                strategy,
                resolvedSec,
                wireguardRequired,
                actualCp,
                actualWk,
                PlacementPlanPreview.QuorumInfo.calculate(actualCp),
                nodePreviews,
                placements,
                totalHourly.setScale(4, RoundingMode.HALF_UP),
                totalMonthly.setScale(2, RoundingMode.HALF_UP),
                extraPublicIpCount,
                publicIpHourlyUsd,
                publicIpMonthlyUsd,
                warnings,
                resolvedSec.summarizeFeatures()
        );
    }

    private List<AssignedNode> applyNodePlanOverrides(
            List<AssignedNode> assigned,
            PlacementPlanRequest req,
            Map<String, CatalogAvailabilityResponse.ProviderAvailability> providerByCode
    ) {
        Map<String, String> overrides = req.nodePlanOverrides();
        boolean hasMasterOverride = req.masterPlanCode() != null && !req.masterPlanCode().isBlank();
        boolean hasWorkerOverride = req.workerPlanCode() != null && !req.workerPlanCode().isBlank();
        boolean hasPerNodeOverride = overrides != null && !overrides.isEmpty();
        if (!hasMasterOverride && !hasWorkerOverride && !hasPerNodeOverride) {
            return assigned;
        }

        List<AssignedNode> updated = new ArrayList<>(assigned.size());
        int cpIdx = 0;
        int wkIdx = 0;
        for (AssignedNode n : assigned) {
            boolean isCp = "control_plane".equals(n.role);
            String nodeName = isCp ? String.format("master%02d", ++cpIdx) : String.format("worker%02d", ++wkIdx);

            String desiredPlanCode = null;
            if (hasPerNodeOverride && overrides.containsKey(nodeName)) {
                desiredPlanCode = overrides.get(nodeName);
            } else if (isCp && hasMasterOverride) {
                desiredPlanCode = req.masterPlanCode();
            } else if (!isCp && hasWorkerOverride) {
                desiredPlanCode = req.workerPlanCode();
            }

            if (desiredPlanCode != null && !desiredPlanCode.isBlank()) {
                CatalogAvailabilityResponse.ProviderAvailability prov = providerByCode.get(n.slot.providerCode);
                if (prov != null && prov.plans() != null) {
                    String targetCode = desiredPlanCode.trim();
                    ClusterNodePlan matched = prov.plans().stream()
                            .filter(p -> p.getPlanCode().equalsIgnoreCase(targetCode))
                            .findFirst()
                            .orElse(null);
                    if (matched != null) {
                        ZoneSlot newSlot = new ZoneSlot(
                                n.slot.providerCode,
                                n.slot.providerDisplayName,
                                n.slot.providerKind,
                                n.slot.metroGroup,
                                n.slot.regionCode,
                                n.slot.zoneCode,
                                matched
                        );
                        updated.add(new AssignedNode(n.role, newSlot));
                        continue;
                    }
                }
            }
            updated.add(n);
        }
        return updated;
    }

    private void validateAndWarnCapacity(
            ClusterEngine engine,
            int actualCp,
            int actualWk,
            List<AssignedNode> assigned,
            List<String> warnings
    ) {
        if (assigned.isEmpty()) return;
        int totalVcpu = 0;
        int totalMemoryGb = 0;
        int minNodeVcpu = Integer.MAX_VALUE;
        int minNodeMemoryGb = Integer.MAX_VALUE;
        int minNodeDiskGb = Integer.MAX_VALUE;
        int minMasterMemoryGb = Integer.MAX_VALUE;
        int minMasterDiskGb = Integer.MAX_VALUE;

        for (AssignedNode n : assigned) {
            if (n.slot == null || n.slot.plan == null) continue;
            int vcpu = n.slot.plan.getVcpu();
            int mem = n.slot.plan.getMemoryGb();
            int disk = n.slot.plan.getDiskGb();
            totalVcpu += vcpu;
            totalMemoryGb += mem;
            minNodeVcpu = Math.min(minNodeVcpu, vcpu);
            minNodeMemoryGb = Math.min(minNodeMemoryGb, mem);
            minNodeDiskGb = Math.min(minNodeDiskGb, disk);
            if ("control_plane".equals(n.role)) {
                minMasterMemoryGb = Math.min(minMasterMemoryGb, mem);
                minMasterDiskGb = Math.min(minMasterDiskGb, disk);
            }
        }

        if (minNodeVcpu == Integer.MAX_VALUE) return;

        if (minNodeVcpu < 2 || minNodeMemoryGb < 2 || minNodeDiskGb < 20) {
            throw new IllegalArgumentException(
                    "Selected node plan (" + minNodeVcpu + "C/" + minNodeMemoryGb + "G/" + minNodeDiskGb
                            + "G) is below Kubernetes minimum (2 vCPU, 2 GB RAM, 20 GB Disk). Please choose a larger Node Plan.");
        }
        if (engine == ClusterEngine.K8S && (minMasterMemoryGb < 4 || minMasterDiskGb < 30)) {
            throw new IllegalArgumentException(
                    "Kubespray control-plane nodes require at least 4 GB RAM and 30 GB Disk (selected "
                            + minMasterMemoryGb + " GB RAM, " + minMasterDiskGb
                            + " GB Disk). Upgrade the Node Plan or switch to K3S.");
        }
        if (totalMemoryGb < 4) {
            throw new IllegalArgumentException(
                    "Total cluster RAM (" + totalMemoryGb
                            + " GB) is below the 4 GB minimum required to install Kubernetes. Add worker nodes or choose a larger Node Plan.");
        }
        if (totalMemoryGb < 8 || totalVcpu < 4) {
            warnings.add("Tight cluster capacity (" + totalVcpu + " vCPU / " + totalMemoryGb
                    + " GB RAM total): Managed A8S add-ons (Ingress, Longhorn, Argo CD) leave limited headroom for workloads. Consider adding worker nodes or upgrading to a larger Node Plan.");
        }
    }

    private List<AssignedNode> resolveSameRegionOrZone(
            PlacementPlanRequest req,
            TopologyMode mode,
            int cpCount,
            int wkCount,
            Map<String, CatalogAvailabilityResponse.ProviderAvailability> providerByCode,
            Map<String, ClusterNodePlan> planByCode,
            List<ZoneSlot> allSlots,
            List<String> warnings
    ) {
        if (mode == TopologyMode.SINGLE) {
            ZoneSlot target = resolveExplicitTargets(req, providerByCode, planByCode, allSlots).stream()
                    .findFirst()
                    .orElseGet(() -> filterByProvider(allSlots, req.selectedProviderCode()).stream()
                            .findFirst().orElse(allSlots.get(0)));
            return assignRoundRobin(List.of(target), cpCount, wkCount);
        }

        // HYBRID + SAME_REGION_OR_ZONE: pick distinct providers inside the SAME metro!
        List<ZoneSlot> explicit = resolveExplicitTargets(req, providerByCode, planByCode, allSlots);
        List<ZoneSlot> candidates = !explicit.isEmpty() ? explicit : pickSameMetroDistinctProviders(allSlots, req.selectedMetroGroup());
        if (candidates.stream().map(s -> s.providerCode).distinct().count() < 2) {
            // Try broadening to any second enabled provider so hybrid stays hybrid
            List<ZoneSlot> distinctProviders = pickOneSlotPerProvider(allSlots, req.selectedMetroGroup());
            if (distinctProviders.size() >= 2) {
                candidates = distinctProviders;
            }
        }
        return assignRoundRobin(candidates, cpCount, wkCount);
    }

    private List<AssignedNode> resolveSpreadAcrossZones(
            PlacementPlanRequest req,
            TopologyMode mode,
            int cpCount,
            int wkCount,
            Map<String, CatalogAvailabilityResponse.ProviderAvailability> providerByCode,
            Map<String, ClusterNodePlan> planByCode,
            List<ZoneSlot> allSlots,
            List<String> warnings
    ) {
        List<ZoneSlot> targets = resolveExplicitTargets(req, providerByCode, planByCode, allSlots);
        if (targets.isEmpty()) {
            if (mode == TopologyMode.SINGLE) {
                targets = filterByProvider(allSlots, req.selectedProviderCode());
            } else {
                targets = req.selectedMetroGroup() != null && !req.selectedMetroGroup().isBlank()
                        ? filterByMetro(allSlots, req.selectedMetroGroup())
                        : allSlots;
                if (targets.isEmpty()) targets = allSlots;
                // Interleave across distinct providers so round-robin hits different clouds first
                targets = interleaveByProvider(targets);
            }
        }
        if (targets.isEmpty()) targets = List.of(allSlots.get(0));
        if (targets.size() < (cpCount + wkCount)) {
            warnings.add("Selected " + targets.size() + " zone(s) for " + (cpCount + wkCount) + " node(s) — extra nodes will wrap round-robin across selected zones.");
        }
        return assignRoundRobin(targets, cpCount, wkCount);
    }

    private List<AssignedNode> resolveCustomSplit(
            PlacementPlanRequest req,
            Map<String, CatalogAvailabilityResponse.ProviderAvailability> providerByCode,
            Map<String, ClusterNodePlan> planByCode,
            List<ZoneSlot> allSlots,
            List<String> warnings
    ) {
        if (req.customPlacements() == null || req.customPlacements().isEmpty()) {
            warnings.add("No custom placement rows provided; falling back to first available zone.");
            return assignRoundRobin(List.of(allSlots.get(0)), Math.max(1, req.controlPlaneCount()), Math.max(0, req.workerCount()));
        }
        List<AssignedNode> result = new ArrayList<>();
        for (ClusterPlacementSpec row : req.customPlacements()) {
            ZoneSlot slot = matchSlot(row.providerCode(), row.regionCode(), row.zoneCode(), row.planCode(), providerByCode, planByCode, allSlots);
            for (int i = 0; i < Math.max(0, row.controlPlaneCount()); i++) {
                result.add(new AssignedNode("control_plane", slot));
            }
            for (int i = 0; i < Math.max(0, row.workerCount()); i++) {
                result.add(new AssignedNode("worker", slot));
            }
        }
        if (result.stream().noneMatch(n -> "control_plane".equals(n.role)) && !result.isEmpty()) {
            warnings.add("Custom split had 0 control-plane nodes; promoted the first node to control_plane.");
            result.set(0, new AssignedNode("control_plane", result.get(0).slot));
        }
        return result;
    }

    private List<AssignedNode> resolveRandomBalanced(
            PlacementPlanRequest req,
            TopologyMode mode,
            int cpCount,
            int wkCount,
            List<ZoneSlot> allSlots,
            List<String> warnings
    ) {
        long seed = req.randomSeed() != null ? req.randomSeed() : System.nanoTime();
        Random rng = new Random(seed);

        if (mode == TopologyMode.SINGLE) {
            List<ZoneSlot> pool = new ArrayList<>(filterByProvider(allSlots, req.selectedProviderCode()));
            if (pool.isEmpty()) pool = new ArrayList<>(allSlots);
            Collections.shuffle(pool, rng);
            return assignRoundRobin(pool, cpCount, wkCount);
        }

        // HYBRID + RANDOM_BALANCED:
        // 1. Prefer keeping Masters inside one metro (low-latency etcd) unless allowCrossMetroRandom = true
        // 2. Guarantee >= 2 distinct providers whenever catalog has >= 2 providers
        List<ZoneSlot> masterPool;
        List<ZoneSlot> workerPool;

        if (!req.allowCrossMetroRandom()) {
            String targetMetro = req.selectedMetroGroup();
            if (targetMetro == null || targetMetro.isBlank()) {
                // Pick a metro that has >= 2 providers (or the metro with the most providers)
                Map<String, Set<String>> providersPerMetro = new LinkedHashMap<>();
                for (ZoneSlot s : allSlots) {
                    providersPerMetro.computeIfAbsent(s.metroGroup, k -> new LinkedHashSet<>()).add(s.providerCode);
                }
                List<String> hybridMetros = providersPerMetro.entrySet().stream()
                        .filter(e -> e.getValue().size() >= 2)
                        .map(Map.Entry::getKey)
                        .toList();
                if (!hybridMetros.isEmpty()) {
                    targetMetro = hybridMetros.get(rng.nextInt(hybridMetros.size()));
                } else {
                    targetMetro = providersPerMetro.entrySet().stream()
                            .max(Comparator.comparingInt(e -> e.getValue().size()))
                            .map(Map.Entry::getKey)
                            .orElse(allSlots.get(0).metroGroup);
                }
            }
            masterPool = new ArrayList<>(filterByMetro(allSlots, targetMetro));
            if (masterPool.isEmpty()) masterPool = new ArrayList<>(allSlots);
            // Workers can spread within the same metro if >= 2 providers exist there, else across all providers
            boolean metroIsHybrid = masterPool.stream().map(s -> s.providerCode).distinct().count() >= 2;
            workerPool = metroIsHybrid ? new ArrayList<>(masterPool) : new ArrayList<>(allSlots);
        } else {
            masterPool = new ArrayList<>(allSlots);
            workerPool = new ArrayList<>(allSlots);
        }

        Collections.shuffle(masterPool, rng);
        Collections.shuffle(workerPool, rng);
        masterPool = interleaveByProvider(masterPool);
        workerPool = interleaveByProvider(workerPool);

        List<AssignedNode> assigned = new ArrayList<>();
        for (int i = 0; i < cpCount; i++) {
            assigned.add(new AssignedNode("control_plane", masterPool.get(i % masterPool.size())));
        }
        // Offset worker selection so if cpCount==1 & wkCount>=1 we immediately pick a DIFFERENT provider!
        Set<String> usedByMasters = new LinkedHashSet<>();
        assigned.forEach(a -> usedByMasters.add(a.slot.providerCode));
        List<ZoneSlot> prioritizedWorkers = new ArrayList<>();
        workerPool.stream().filter(s -> !usedByMasters.contains(s.providerCode)).forEach(prioritizedWorkers::add);
        workerPool.stream().filter(s -> usedByMasters.contains(s.providerCode)).forEach(prioritizedWorkers::add);

        for (int i = 0; i < wkCount; i++) {
            assigned.add(new AssignedNode("worker", prioritizedWorkers.get(i % prioritizedWorkers.size())));
        }
        return assigned;
    }

    private List<AssignedNode> assignRoundRobin(List<ZoneSlot> slots, int cpCount, int wkCount) {
        List<AssignedNode> out = new ArrayList<>();
        int cursor = 0;
        for (int i = 0; i < cpCount; i++) {
            out.add(new AssignedNode("control_plane", slots.get(cursor % slots.size())));
            cursor++;
        }
        for (int i = 0; i < wkCount; i++) {
            out.add(new AssignedNode("worker", slots.get(cursor % slots.size())));
            cursor++;
        }
        return out;
    }

    private List<ZoneSlot> resolveExplicitTargets(
            PlacementPlanRequest req,
            Map<String, CatalogAvailabilityResponse.ProviderAvailability> providerByCode,
            Map<String, ClusterNodePlan> planByCode,
            List<ZoneSlot> allSlots
    ) {
        if (req.selectedTargets() == null || req.selectedTargets().isEmpty()) return List.of();
        List<ZoneSlot> resolved = new ArrayList<>();
        for (PlacementPlanRequest.PlacementTarget t : req.selectedTargets()) {
            resolved.add(matchSlot(t.providerCode(), t.regionCode(), t.zoneCode(),
                    t.planCode() != null ? t.planCode() : req.defaultPlanCode(),
                    providerByCode, planByCode, allSlots));
        }
        return resolved;
    }

    private ZoneSlot matchSlot(
            String providerCode,
            String regionCode,
            String zoneCode,
            String planCode,
            Map<String, CatalogAvailabilityResponse.ProviderAvailability> providerByCode,
            Map<String, ClusterNodePlan> planByCode,
            List<ZoneSlot> allSlots
    ) {
        ZoneSlot matched = allSlots.stream()
                .filter(s -> providerCode == null || s.providerCode.equalsIgnoreCase(providerCode))
                .filter(s -> regionCode == null || regionCode.isBlank() || s.regionCode.equalsIgnoreCase(regionCode))
                .filter(s -> zoneCode == null || zoneCode.isBlank() || s.zoneCode.equalsIgnoreCase(zoneCode))
                .findFirst()
                .orElseGet(() -> allSlots.stream()
                        .filter(s -> providerCode == null || s.providerCode.equalsIgnoreCase(providerCode))
                        .findFirst()
                        .orElse(allSlots.get(0)));

        ClusterNodePlan chosenPlan = matched.plan;
        if (planCode != null && !planCode.isBlank()) {
            ClusterNodePlan explicit = planByCode.get(planCode.toLowerCase(Locale.ROOT));
            if (explicit != null) chosenPlan = explicit;
        }
        String effectiveZone = (zoneCode != null && !zoneCode.isBlank()) ? zoneCode : matched.zoneCode;
        return new ZoneSlot(matched.providerCode, matched.providerDisplayName, matched.providerKind,
                matched.metroGroup, matched.regionCode, effectiveZone, chosenPlan);
    }

    private List<ZoneSlot> flattenAllSlots(
            CatalogAvailabilityResponse catalog,
            String defaultPlanCode,
            Map<String, ClusterNodePlan> planByCode
    ) {
        ClusterNodePlan globalDefault = defaultPlanCode != null ? planByCode.get(defaultPlanCode.toLowerCase(Locale.ROOT)) : null;
        List<ZoneSlot> slots = new ArrayList<>();
        for (CatalogAvailabilityResponse.ProviderAvailability p : catalog.providers()) {
            ClusterNodePlan providerPlan = (globalDefault != null && Objects.equals(globalDefault.getProviderId(), p.providerId()))
                    ? globalDefault
                    : (!p.plans().isEmpty() ? p.plans().get(0) : globalDefault);
            for (CatalogAvailabilityResponse.RegionOption r : p.regions()) {
                List<String> zones = (r.zones() != null && !r.zones().isEmpty()) ? r.zones() : List.of(r.regionCode());
                for (String z : zones) {
                    slots.add(new ZoneSlot(
                            p.providerCode(), p.providerDisplayName(), p.providerKind(),
                            r.metroGroup(), r.regionCode(), z, providerPlan
                    ));
                }
            }
        }
        return slots;
    }

    private List<ZoneSlot> filterByProvider(List<ZoneSlot> slots, String providerCode) {
        if (providerCode == null || providerCode.isBlank()) {
            String first = slots.get(0).providerCode;
            return slots.stream().filter(s -> s.providerCode.equalsIgnoreCase(first)).toList();
        }
        return slots.stream().filter(s -> s.providerCode.equalsIgnoreCase(providerCode)).toList();
    }

    private List<ZoneSlot> filterByMetro(List<ZoneSlot> slots, String metroGroup) {
        if (metroGroup == null || metroGroup.isBlank()) return slots;
        return slots.stream().filter(s -> s.metroGroup.equalsIgnoreCase(metroGroup)).toList();
    }

    private List<ZoneSlot> pickSameMetroDistinctProviders(List<ZoneSlot> allSlots, String preferredMetro) {
        List<ZoneSlot> pool = (preferredMetro != null && !preferredMetro.isBlank())
                ? filterByMetro(allSlots, preferredMetro)
                : allSlots;
        if (pool.isEmpty()) pool = allSlots;
        // Group by metro and pick the metro with the most distinct providers if preferredMetro wasn't specified
        if (preferredMetro == null || preferredMetro.isBlank()) {
            Map<String, List<ZoneSlot>> byMetro = new LinkedHashMap<>();
            for (ZoneSlot s : pool) byMetro.computeIfAbsent(s.metroGroup, k -> new ArrayList<>()).add(s);
            pool = byMetro.values().stream()
                    .max(Comparator.comparingLong(list -> list.stream().map(s -> s.providerCode).distinct().count()))
                    .orElse(pool);
        }
        return pickOneSlotPerProvider(pool, null);
    }

    private List<ZoneSlot> pickOneSlotPerProvider(List<ZoneSlot> slots, String preferMetro) {
        Map<String, ZoneSlot> byProvider = new LinkedHashMap<>();
        if (preferMetro != null && !preferMetro.isBlank()) {
            for (ZoneSlot s : slots) {
                if (s.metroGroup.equalsIgnoreCase(preferMetro)) {
                    byProvider.putIfAbsent(s.providerCode, s);
                }
            }
        }
        for (ZoneSlot s : slots) {
            byProvider.putIfAbsent(s.providerCode, s);
        }
        return new ArrayList<>(byProvider.values());
    }

    private List<ZoneSlot> interleaveByProvider(List<ZoneSlot> slots) {
        Map<String, List<ZoneSlot>> buckets = new LinkedHashMap<>();
        for (ZoneSlot s : slots) {
            buckets.computeIfAbsent(s.providerCode, k -> new ArrayList<>()).add(s);
        }
        List<ZoneSlot> interleaved = new ArrayList<>();
        int maxLen = buckets.values().stream().mapToInt(List::size).max().orElse(0);
        for (int i = 0; i < maxLen; i++) {
            for (List<ZoneSlot> bucket : buckets.values()) {
                if (i < bucket.size()) {
                    interleaved.add(bucket.get(i));
                }
            }
        }
        return interleaved;
    }

    private String resolveMetro(InfraRegion r) {
        if (r.getMetroGroup() != null && !r.getMetroGroup().isBlank()) {
            return r.getMetroGroup().trim().toUpperCase(Locale.ROOT);
        }
        return InfraCatalogServiceImpl.inferMetroGroup(r.getCode(), r.getCountryCode(), r.getDisplayName());
    }

    private List<String> resolveZones(InfraRegion r) {
        if (r.getZones() != null && !r.getZones().isEmpty()) {
            return r.getZones();
        }
        return r.getCode() != null ? List.of(r.getCode()) : List.of();
    }

    private String formatMetroDisplayName(String metroCode) {
        return switch (metroCode.toUpperCase(Locale.ROOT)) {
            case "SINGAPORE" -> "Singapore (Southeast Asia)";
            case "PHNOM_PENH" -> "Phnom Penh (Cambodia)";
            case "TOKYO" -> "Tokyo (Northeast Asia)";
            case "TAIWAN" -> "Taiwan (East Asia)";
            case "FRANKFURT" -> "Frankfurt (Europe Central)";
            case "US_EAST" -> "US East (Virginia)";
            default -> metroCode.replace('_', ' ');
        };
    }

    private record ZoneSlot(
            String providerCode,
            String providerDisplayName,
            String providerKind,
            String metroGroup,
            String regionCode,
            String zoneCode,
            ClusterNodePlan plan
    ) {}

    private record AssignedNode(String role, ZoneSlot slot) {}

    private static final class PlacementAccumulator {
        final ZoneSlot slot;
        int cpCount = 0;
        int wkCount = 0;

        PlacementAccumulator(ZoneSlot slot) {
            this.slot = slot;
        }
    }
}
