package co.istad.provisioner.service;

import co.istad.provisioner.domain.enums.NodeTierType;
import co.istad.provisioner.domain.model.ClusterNodePlan;
import co.istad.provisioner.domain.model.InfraMetro;
import co.istad.provisioner.domain.model.InfraProvider;
import co.istad.provisioner.domain.model.InfraRegion;
import co.istad.provisioner.domain.model.ProviderInstanceType;
import co.istad.provisioner.service.port.input.InfraCatalogUseCase;
import co.istad.provisioner.service.port.output.ProvisionerRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InfraCatalogServiceImpl implements InfraCatalogUseCase {

    private final ProvisionerRepositoryPort repositoryPort;

    @Override
    @Transactional
    public InfraProvider registerProvider(InfraProvider provider) {
        if (provider.getId() == null) {
            provider.setId(UUID.randomUUID());
        }
        Instant now = Instant.now();
        if (provider.getCreatedAt() == null) {
            provider.setCreatedAt(now);
        }
        provider.setUpdatedAt(now);
        return repositoryPort.saveProvider(provider);
    }

    @Override
    @Transactional
    public InfraProvider updateProvider(UUID id, InfraProvider patch) {
        InfraProvider existing = repositoryPort.findProviderById(id)
                .orElseThrow(() -> new IllegalArgumentException("Provider not found: " + id));
        if (patch.getCode() != null && !patch.getCode().isBlank()) {
            existing.setCode(patch.getCode().trim());
        }
        if (patch.getDisplayName() != null && !patch.getDisplayName().isBlank()) {
            existing.setDisplayName(patch.getDisplayName().trim());
        }
        if (patch.getProviderKind() != null) {
            existing.setProviderKind(patch.getProviderKind());
        }
        if (patch.getDriverType() != null) {
            existing.setDriverType(patch.getDriverType());
        }
        if (patch.getModulePath() != null) {
            existing.setModulePath(patch.getModulePath().isBlank() ? null : patch.getModulePath().trim());
        }
        if (patch.getCredentialsSecretRef() != null) {
            existing.setCredentialsSecretRef(patch.getCredentialsSecretRef().isBlank() ? null : patch.getCredentialsSecretRef().trim());
        }
        if (patch.getProviderConfig() != null) {
            existing.setProviderConfig(patch.getProviderConfig());
        }
        existing.setEnabled(patch.isEnabled());
        existing.setUpdatedAt(Instant.now());
        return repositoryPort.saveProvider(existing);
    }

    @Override
    @Transactional
    public void deleteProvider(UUID id) {
        long activeRefs = repositoryPort.findAllClusters().stream()
                .filter(c -> id.equals(c.getProviderId()) && c.getStatus() == null || !"DESTROYED".equals(c.getStatus().name()))
                .count();
        if (activeRefs > 0) {
            throw new IllegalStateException("Cannot delete provider: " + activeRefs + " cluster(s) still reference it.");
        }
        repositoryPort.deleteProviderById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfraProvider> listProviders(boolean onlyEnabled) {
        return repositoryPort.findAllProviders(onlyEnabled);
    }

    @Override
    @Transactional
    public InfraRegion registerRegion(InfraRegion region) {
        if (region.getId() == null) {
            region.setId(UUID.randomUUID());
        }
        if (region.getCreatedAt() == null) {
            region.setCreatedAt(Instant.now());
        }
        normalizeRegionGeography(region);
        ensureMetroExists(region.getMetroGroup(), region.getCountryCode());
        return repositoryPort.saveRegion(region);
    }

    @Override
    @Transactional
    public InfraRegion updateRegion(UUID id, InfraRegion patch) {
        InfraRegion existing = repositoryPort.findRegionById(id)
                .orElseThrow(() -> new IllegalArgumentException("Region not found: " + id));
        if (patch.getProviderId() != null) {
            existing.setProviderId(patch.getProviderId());
        }
        if (patch.getCode() != null && !patch.getCode().isBlank()) {
            existing.setCode(patch.getCode().trim());
        }
        if (patch.getDisplayName() != null && !patch.getDisplayName().isBlank()) {
            existing.setDisplayName(patch.getDisplayName().trim());
        }
        if (patch.getCountryCode() != null && !patch.getCountryCode().isBlank()) {
            existing.setCountryCode(patch.getCountryCode().trim().toUpperCase());
        }
        if (patch.getMetroGroup() != null) {
            existing.setMetroGroup(patch.getMetroGroup().isBlank() ? null : patch.getMetroGroup().trim().toUpperCase());
        }
        if (patch.getZones() != null) {
            existing.setZones(patch.getZones().stream().map(String::trim).filter(s -> !s.isEmpty()).distinct().toList());
        }
        if (patch.getRegionConfig() != null) {
            existing.setRegionConfig(patch.getRegionConfig());
        }
        existing.setEnabled(patch.isEnabled());
        normalizeRegionGeography(existing);
        ensureMetroExists(existing.getMetroGroup(), existing.getCountryCode());
        return repositoryPort.saveRegion(existing);
    }

    private void ensureMetroExists(String metroCode, String countryCode) {
        if (metroCode == null || metroCode.isBlank()) {
            return;
        }
        String normalized = metroCode.trim().toUpperCase().replace(" ", "_");
        if (repositoryPort.findMetroByCode(normalized).isPresent()) {
            return;
        }
        String[] words = normalized.toLowerCase().split("_+");
        StringBuilder display = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (!display.isEmpty()) display.append(' ');
            display.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        repositoryPort.saveMetro(InfraMetro.builder()
                .id(UUID.randomUUID())
                .code(normalized)
                .displayName(display.isEmpty() ? normalized : display.toString())
                .countryCode(countryCode != null && !countryCode.isBlank() ? countryCode.trim().toUpperCase() : "SG")
                .createdAt(Instant.now())
                .build());
    }

    private void normalizeRegionGeography(InfraRegion region) {
        if (region.getMetroGroup() == null || region.getMetroGroup().isBlank()) {
            region.setMetroGroup(inferMetroGroup(region.getCode(), region.getCountryCode(), region.getDisplayName()));
        } else {
            region.setMetroGroup(region.getMetroGroup().trim().toUpperCase().replace(" ", "_"));
        }
        if (region.getZones() == null || region.getZones().isEmpty()) {
            region.setZones(region.getCode() != null ? List.of(region.getCode()) : List.of());
        }
    }

    public static String inferMetroGroup(String code, String countryCode, String displayName) {
        String combined = ((code != null ? code : "") + " " + (displayName != null ? displayName : "")).toLowerCase();
        if (combined.contains("singapore") || combined.contains("asia-southeast1") || combined.contains("ap-southeast-1") || combined.equals("sin") || combined.contains("sgp")) {
            return "SINGAPORE";
        }
        if (combined.contains("phnom") || combined.contains("kh-pnh") || combined.contains("cambodia")) {
            return "PHNOM_PENH";
        }
        if (combined.contains("tokyo") || combined.contains("asia-northeast1") || combined.contains("ap-northeast-1")) {
            return "TOKYO";
        }
        if (combined.contains("taiwan") || combined.contains("asia-east1")) {
            return "TAIWAN";
        }
        if (combined.contains("frankfurt") || combined.contains("eu-central") || combined.contains("europe-west3") || combined.contains("fra")) {
            return "FRANKFURT";
        }
        if (combined.contains("us-east") || combined.contains("virginia") || combined.contains("nyc")) {
            return "US_EAST";
        }
        return (countryCode != null && !countryCode.isBlank()) ? countryCode.trim().toUpperCase() : "GLOBAL";
    }

    @Override
    @Transactional
    public void deleteRegion(UUID id) {
        long activeRefs = repositoryPort.findAllClusters().stream()
                .filter(c -> id.equals(c.getRegionId()) && c.getStatus() == null || !"DESTROYED".equals(c.getStatus().name()))
                .count();
        if (activeRefs > 0) {
            throw new IllegalStateException("Cannot delete region: " + activeRefs + " cluster(s) still reference it.");
        }
        repositoryPort.deleteRegionById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfraRegion> listRegionsByProvider(UUID providerId, boolean onlyEnabled) {
        return repositoryPort.findRegionsByProvider(providerId, onlyEnabled);
    }

    @Override
    @Transactional
    public ClusterNodePlan registerNodePlan(ClusterNodePlan plan) {
        if (plan.getId() == null) {
            plan.setId(UUID.randomUUID());
        }
        if (plan.getCreatedAt() == null) {
            plan.setCreatedAt(Instant.now());
        }
        return repositoryPort.saveNodePlan(plan);
    }

    @Override
    @Transactional
    public ClusterNodePlan updateNodePlan(UUID id, ClusterNodePlan patch) {
        ClusterNodePlan existing = repositoryPort.findNodePlanById(id)
                .orElseThrow(() -> new IllegalArgumentException("Node plan not found: " + id));
        if (patch.getProviderId() != null) {
            existing.setProviderId(patch.getProviderId());
        }
        if (patch.getPlanCode() != null && !patch.getPlanCode().isBlank()) {
            existing.setPlanCode(patch.getPlanCode().trim());
        }
        if (patch.getDisplayName() != null && !patch.getDisplayName().isBlank()) {
            existing.setDisplayName(patch.getDisplayName().trim());
        }
        if (patch.getTierType() != null) {
            existing.setTierType(patch.getTierType());
        }
        if (patch.getVcpu() > 0) existing.setVcpu(patch.getVcpu());
        if (patch.getMemoryGb() > 0) existing.setMemoryGb(patch.getMemoryGb());
        if (patch.getDiskGb() > 0) existing.setDiskGb(patch.getDiskGb());
        if (patch.getProviderInstanceType() != null && !patch.getProviderInstanceType().isBlank()) {
            existing.setProviderInstanceType(patch.getProviderInstanceType().trim());
        }
        if (patch.getCostMonthlyUsd() != null) existing.setCostMonthlyUsd(patch.getCostMonthlyUsd());
        if (patch.getPriceMonthlyUsd() != null) existing.setPriceMonthlyUsd(patch.getPriceMonthlyUsd());
        if (patch.getPriceHourlyUsd() != null) existing.setPriceHourlyUsd(patch.getPriceHourlyUsd());
        if (patch.getHaFeeMonthlyUsd() != null) existing.setHaFeeMonthlyUsd(patch.getHaFeeMonthlyUsd());
        if (patch.getHaFeeHourlyUsd() != null) existing.setHaFeeHourlyUsd(patch.getHaFeeHourlyUsd());
        existing.setEnabled(patch.isEnabled());
        return repositoryPort.saveNodePlan(existing);
    }

    @Override
    @Transactional
    public void deleteNodePlan(UUID id) {
        long activeRefs = repositoryPort.findAllClusters().stream()
                .filter(c -> id.equals(c.getNodePlanId()) && c.getStatus() == null || !"DESTROYED".equals(c.getStatus().name()))
                .count();
        if (activeRefs > 0) {
            throw new IllegalStateException("Cannot delete node plan: " + activeRefs + " cluster(s) still reference it.");
        }
        repositoryPort.deleteNodePlanById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClusterNodePlan> listNodePlans(UUID providerId, boolean onlyEnabled) {
        return repositoryPort.findNodePlans(providerId, onlyEnabled);
    }

    @Override
    @Transactional
    public ProviderInstanceType registerInstanceType(ProviderInstanceType type) {
        if (type.getProviderId() == null) {
            throw new IllegalArgumentException("providerId is required");
        }
        if (type.getInstanceType() == null || type.getInstanceType().isBlank()) {
            throw new IllegalArgumentException("instanceType is required");
        }
        if (type.getVcpu() <= 0) {
            throw new IllegalArgumentException("vcpu must be positive");
        }
        if (type.getMemoryGb() <= 0) {
            throw new IllegalArgumentException("memoryGb must be positive");
        }
        if (type.getId() == null) {
            type.setId(UUID.randomUUID());
        }
        if (type.getTierType() == null) {
            type.setTierType(NodeTierType.SHARED_CPU);
        }
        if (type.getCreatedAt() == null) {
            type.setCreatedAt(Instant.now());
        }
        type.setInstanceType(type.getInstanceType().trim());
        return repositoryPort.saveInstanceType(type);
    }

    @Override
    @Transactional
    public ProviderInstanceType updateInstanceType(UUID id, ProviderInstanceType patch) {
        ProviderInstanceType existing = repositoryPort.findInstanceTypes(null).stream()
                .filter(t -> id.equals(t.getId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Instance type not found: " + id));
        if (patch.getProviderId() != null) existing.setProviderId(patch.getProviderId());
        if (patch.getInstanceType() != null && !patch.getInstanceType().isBlank()) {
            existing.setInstanceType(patch.getInstanceType().trim());
        }
        if (patch.getTierType() != null) existing.setTierType(patch.getTierType());
        if (patch.getVcpu() > 0) existing.setVcpu(patch.getVcpu());
        if (patch.getMemoryGb() > 0) existing.setMemoryGb(patch.getMemoryGb());
        return repositoryPort.saveInstanceType(existing);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProviderInstanceType> listInstanceTypes(UUID providerId) {
        return repositoryPort.findInstanceTypes(providerId);
    }

    @Override
    @Transactional
    public void deleteInstanceType(UUID id) {
        repositoryPort.deleteInstanceTypeById(id);
    }

    @Override
    @Transactional
    public InfraMetro registerMetro(InfraMetro metro) {
        if (metro.getCode() == null || metro.getCode().isBlank()) {
            throw new IllegalArgumentException("Metro code is required");
        }
        if (metro.getDisplayName() == null || metro.getDisplayName().isBlank()) {
            throw new IllegalArgumentException("Metro displayName is required");
        }
        if (metro.getId() == null) {
            metro.setId(UUID.randomUUID());
        }
        if (metro.getCreatedAt() == null) {
            metro.setCreatedAt(Instant.now());
        }
        metro.setCode(metro.getCode().trim().toUpperCase().replace(" ", "_"));
        metro.setDisplayName(metro.getDisplayName().trim());
        metro.setCountryCode(
                metro.getCountryCode() != null && !metro.getCountryCode().isBlank()
                        ? metro.getCountryCode().trim().toUpperCase()
                        : "SG"
        );
        return repositoryPort.saveMetro(metro);
    }

    @Override
    @Transactional
    public InfraMetro updateMetro(UUID id, InfraMetro patch) {
        InfraMetro existing = repositoryPort.findAllMetros().stream()
                .filter(m -> id.equals(m.getId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Metro not found: " + id));
        if (patch.getCode() != null && !patch.getCode().isBlank()) {
            existing.setCode(patch.getCode().trim().toUpperCase().replace(" ", "_"));
        }
        if (patch.getDisplayName() != null && !patch.getDisplayName().isBlank()) {
            existing.setDisplayName(patch.getDisplayName().trim());
        }
        if (patch.getCountryCode() != null && !patch.getCountryCode().isBlank()) {
            existing.setCountryCode(patch.getCountryCode().trim().toUpperCase());
        }
        return repositoryPort.saveMetro(existing);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfraMetro> listMetros() {
        return repositoryPort.findAllMetros();
    }

    @Override
    @Transactional
    public void deleteMetro(UUID id) {
        repositoryPort.deleteMetroById(id);
    }
}
