package co.istad.provisioner.dataaccess.adapter;

import co.istad.provisioner.dataaccess.entity.ClusterNodePlanJpaEntity;
import co.istad.provisioner.dataaccess.entity.InfraMetroJpaEntity;
import co.istad.provisioner.dataaccess.entity.InfraProviderJpaEntity;
import co.istad.provisioner.dataaccess.entity.InfraRegionJpaEntity;
import co.istad.provisioner.dataaccess.entity.ProviderInstanceTypeJpaEntity;
import co.istad.provisioner.dataaccess.entity.ProvisionedClusterJpaEntity;
import co.istad.provisioner.dataaccess.entity.ProvisioningJobJpaEntity;
import co.istad.provisioner.dataaccess.repository.ClusterNodePlanJpaRepository;
import co.istad.provisioner.dataaccess.repository.InfraMetroJpaRepository;
import co.istad.provisioner.dataaccess.repository.InfraProviderJpaRepository;
import co.istad.provisioner.dataaccess.repository.InfraRegionJpaRepository;
import co.istad.provisioner.dataaccess.repository.ProviderInstanceTypeJpaRepository;
import co.istad.provisioner.dataaccess.repository.ProvisionedClusterJpaRepository;
import co.istad.provisioner.dataaccess.repository.ProvisioningJobJpaRepository;
import co.istad.provisioner.domain.enums.BillingCycle;
import co.istad.provisioner.domain.enums.DriverType;
import co.istad.provisioner.domain.enums.NodeTierType;
import co.istad.provisioner.domain.enums.ProviderKind;
import co.istad.provisioner.domain.enums.ProvisionedClusterStatus;
import co.istad.provisioner.domain.enums.ProvisioningAction;
import co.istad.provisioner.domain.enums.ProvisioningJobStatus;
import co.istad.provisioner.domain.model.ClusterNodePlan;
import co.istad.provisioner.domain.model.InfraMetro;
import co.istad.provisioner.domain.model.InfraProvider;
import co.istad.provisioner.domain.model.InfraRegion;
import co.istad.provisioner.domain.model.ProviderInstanceType;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.domain.model.ProvisioningJob;
import co.istad.provisioner.service.port.output.ProvisionerRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ProvisionerRepositoryAdapter implements ProvisionerRepositoryPort {

    private final InfraProviderJpaRepository providerRepo;
    private final InfraMetroJpaRepository metroRepo;
    private final InfraRegionJpaRepository regionRepo;
    private final ClusterNodePlanJpaRepository planRepo;
    private final ProviderInstanceTypeJpaRepository instanceTypeRepo;
    private final ProvisionedClusterJpaRepository clusterRepo;
    private final ProvisioningJobJpaRepository jobRepo;

    @Override
    public InfraProvider saveProvider(InfraProvider p) {
        return toDomain(providerRepo.save(InfraProviderJpaEntity.builder()
                .id(p.getId())
                .code(p.getCode())
                .displayName(p.getDisplayName())
                .providerKind(p.getProviderKind().name())
                .driverType(p.getDriverType().name())
                .modulePath(p.getModulePath())
                .credentialsSecretRef(p.getCredentialsSecretRef())
                .providerConfig(p.getProviderConfig())
                .enabled(p.isEnabled())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build()));
    }

    @Override
    public Optional<InfraProvider> findProviderById(UUID id) {
        return providerRepo.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<InfraProvider> findProviderByCode(String code) {
        return providerRepo.findByCodeIgnoreCase(code).map(this::toDomain);
    }

    @Override
    public List<InfraProvider> findAllProviders(boolean onlyEnabled) {
        List<InfraProviderJpaEntity> entities = onlyEnabled ? providerRepo.findAllByEnabledTrue() : providerRepo.findAll();
        return entities.stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional
    public void deleteProviderById(UUID id) {
        planRepo.findAllByProviderId(id).forEach(p -> planRepo.deleteById(p.getId()));
        regionRepo.findAllByProviderId(id).forEach(r -> regionRepo.deleteById(r.getId()));
        providerRepo.deleteById(id);
    }

    @Override
    public InfraRegion saveRegion(InfraRegion r) {
        return toDomain(regionRepo.save(InfraRegionJpaEntity.builder()
                .id(r.getId())
                .providerId(r.getProviderId())
                .code(r.getCode())
                .displayName(r.getDisplayName())
                .countryCode(r.getCountryCode())
                .metroGroup(r.getMetroGroup())
                .zones(r.getZones())
                .regionConfig(r.getRegionConfig())
                .enabled(r.isEnabled())
                .createdAt(r.getCreatedAt())
                .build()));
    }

    @Override
    public Optional<InfraRegion> findRegionById(UUID id) {
        return regionRepo.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<InfraRegion> findRegionByProviderAndCode(UUID providerId, String code) {
        return regionRepo.findByProviderIdAndCodeIgnoreCase(providerId, code).map(this::toDomain);
    }

    @Override
    public List<InfraRegion> findRegionsByProvider(UUID providerId, boolean onlyEnabled) {
        List<InfraRegionJpaEntity> entities = onlyEnabled
                ? regionRepo.findAllByProviderIdAndEnabledTrue(providerId)
                : regionRepo.findAllByProviderId(providerId);
        return entities.stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional
    public void deleteRegionById(UUID id) {
        regionRepo.deleteById(id);
    }

    @Override
    public ClusterNodePlan saveNodePlan(ClusterNodePlan plan) {
        return toDomain(planRepo.save(ClusterNodePlanJpaEntity.builder()
                .id(plan.getId())
                .providerId(plan.getProviderId())
                .planCode(plan.getPlanCode())
                .displayName(plan.getDisplayName())
                .tierType(plan.getTierType().name())
                .vcpu(plan.getVcpu())
                .memoryGb(plan.getMemoryGb())
                .diskGb(plan.getDiskGb())
                .providerInstanceType(plan.getProviderInstanceType())
                .costMonthlyUsd(plan.getCostMonthlyUsd() != null ? plan.getCostMonthlyUsd() : BigDecimal.ZERO)
                .priceMonthlyUsd(plan.getPriceMonthlyUsd() != null ? plan.getPriceMonthlyUsd() : BigDecimal.ZERO)
                .priceHourlyUsd(plan.getPriceHourlyUsd() != null ? plan.getPriceHourlyUsd() : BigDecimal.ZERO)
                .haFeeMonthlyUsd(plan.getHaFeeMonthlyUsd() != null ? plan.getHaFeeMonthlyUsd() : BigDecimal.ZERO)
                .haFeeHourlyUsd(plan.getHaFeeHourlyUsd() != null ? plan.getHaFeeHourlyUsd() : BigDecimal.ZERO)
                .enabled(plan.isEnabled())
                .createdAt(plan.getCreatedAt())
                .build()));
    }

    @Override
    public Optional<ClusterNodePlan> findNodePlanById(UUID id) {
        return planRepo.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<ClusterNodePlan> findNodePlanByCode(String planCode) {
        return planRepo.findByPlanCodeIgnoreCase(planCode).map(this::toDomain);
    }

    @Override
    public List<ClusterNodePlan> findNodePlans(UUID providerId, boolean onlyEnabled) {
        List<ClusterNodePlanJpaEntity> entities;
        if (providerId != null) {
            entities = onlyEnabled
                    ? planRepo.findAllByProviderIdAndEnabledTrue(providerId)
                    : planRepo.findAllByProviderId(providerId);
        } else {
            entities = onlyEnabled ? planRepo.findAllByEnabledTrue() : planRepo.findAll();
        }
        return entities.stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional
    public void deleteNodePlanById(UUID id) {
        planRepo.deleteById(id);
    }

    @Override
    public ProvisionedCluster saveCluster(ProvisionedCluster c) {
        return toDomain(clusterRepo.save(ProvisionedClusterJpaEntity.builder()
                .id(c.getId())
                .clusterId(c.getClusterId())
                .orderId(c.getOrderId())
                .workspaceId(c.getWorkspaceId())
                .providerId(c.getProviderId())
                .regionId(c.getRegionId())
                .nodePlanId(c.getNodePlanId())
                .clusterName(c.getClusterName())
                .k8sVersion(c.getK8sVersion())
                .topologyMode(c.getTopologyMode())
                .clusterEngine(c.getClusterEngine())
                .securityProfile(c.getSecurityProfile())
                .provisionMode(c.getProvisionMode() != null && !c.getProvisionMode().isBlank() ? c.getProvisionMode() : "MANAGED")
                .ownerType(c.getOwnerType() != null && !c.getOwnerType().isBlank() ? c.getOwnerType() : "CUSTOMER")
                .encryptedSshPrivateKey(c.getEncryptedSshPrivateKey())
                .nodeCount(c.getNodeCount())
                .highAvailability(c.isHighAvailability())
                .billingCycle(c.getBillingCycle().name())
                .status(c.getStatus().name())
                .tfStateWorkspace(c.getTfStateWorkspace())
                .provisionedNodes(c.getProvisionedNodes())
                .lastBilledAt(c.getLastBilledAt())
                .billingStatus(c.getBillingStatus() != null ? c.getBillingStatus() : "ACTIVE")
                .paidUntil(c.getPaidUntil())
                .archivedAt(c.getArchivedAt())
                .archiveSnapshotRef(c.getArchiveSnapshotRef())
                .lastNotifiedStage(c.getLastNotifiedStage())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .destroyedAt(c.getDestroyedAt())
                .build()));
    }

    @Override
    public Optional<ProvisionedCluster> findClusterByClusterId(UUID clusterId) {
        return clusterRepo.findByClusterId(clusterId).map(this::toDomain);
    }

    @Override
    public List<ProvisionedCluster> findAllClusters() {
        return clusterRepo.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public List<ProvisionedCluster> findClustersByWorkspaceId(UUID workspaceId) {
        return clusterRepo.findAllByWorkspaceIdOrderByCreatedAtDesc(workspaceId).stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional
    public void deleteClusterByClusterId(UUID clusterId) {
        clusterRepo.findByClusterId(clusterId).ifPresent(clusterRepo::delete);
    }

    @Override
    public ProvisioningJob saveJob(ProvisioningJob j) {
        return toDomain(jobRepo.save(ProvisioningJobJpaEntity.builder()
                .id(j.getId())
                .provisionedClusterId(j.getProvisionedClusterId())
                .action(j.getAction().name())
                .status(j.getStatus().name())
                .inputVars(j.getInputVars())
                .outputLogs(j.getOutputLogs())
                .errorMessage(j.getErrorMessage())
                .startedAt(j.getStartedAt())
                .finishedAt(j.getFinishedAt())
                .build()));
    }

    @Override
    public List<ProvisioningJob> findJobsByProvisionedClusterId(UUID provisionedClusterId) {
        return jobRepo.findAllByProvisionedClusterIdOrderByStartedAtDesc(provisionedClusterId)
                .stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional
    public void deleteJobsByProvisionedClusterId(UUID provisionedClusterId) {
        jobRepo.deleteAllByProvisionedClusterId(provisionedClusterId);
    }

    @Override
    public ProviderInstanceType saveInstanceType(ProviderInstanceType t) {
        return toDomain(instanceTypeRepo.save(ProviderInstanceTypeJpaEntity.builder()
                .id(t.getId())
                .providerId(t.getProviderId())
                .instanceType(t.getInstanceType())
                .vcpu(t.getVcpu())
                .memoryGb(t.getMemoryGb())
                .tierType(t.getTierType().name())
                .createdAt(t.getCreatedAt())
                .build()));
    }

    @Override
    public List<ProviderInstanceType> findInstanceTypes(UUID providerId) {
        List<ProviderInstanceTypeJpaEntity> list = providerId != null
                ? instanceTypeRepo.findAllByProviderIdOrderByVcpuAscMemoryGbAsc(providerId)
                : instanceTypeRepo.findAllByOrderByProviderIdAscVcpuAscMemoryGbAsc();
        return list.stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional
    public void deleteInstanceTypeById(UUID id) {
        instanceTypeRepo.deleteById(id);
    }

    @Override
    public InfraMetro saveMetro(InfraMetro m) {
        return toDomain(metroRepo.save(InfraMetroJpaEntity.builder()
                .id(m.getId())
                .code(m.getCode())
                .displayName(m.getDisplayName())
                .countryCode(m.getCountryCode())
                .createdAt(m.getCreatedAt())
                .build()));
    }

    @Override
    public Optional<InfraMetro> findMetroByCode(String code) {
        return metroRepo.findByCodeIgnoreCase(code).map(this::toDomain);
    }

    @Override
    public List<InfraMetro> findAllMetros() {
        return metroRepo.findAllByOrderByCodeAsc().stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional
    public void deleteMetroById(UUID id) {
        metroRepo.deleteById(id);
    }

    private InfraProvider toDomain(InfraProviderJpaEntity e) {
        return InfraProvider.builder()
                .id(e.getId())
                .code(e.getCode())
                .displayName(e.getDisplayName())
                .providerKind(ProviderKind.valueOf(e.getProviderKind()))
                .driverType(DriverType.valueOf(e.getDriverType()))
                .modulePath(e.getModulePath())
                .credentialsSecretRef(e.getCredentialsSecretRef())
                .providerConfig(e.getProviderConfig())
                .enabled(e.isEnabled())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private InfraRegion toDomain(InfraRegionJpaEntity e) {
        return InfraRegion.builder()
                .id(e.getId())
                .providerId(e.getProviderId())
                .code(e.getCode())
                .displayName(e.getDisplayName())
                .countryCode(e.getCountryCode())
                .metroGroup(e.getMetroGroup())
                .zones(e.getZones())
                .regionConfig(e.getRegionConfig())
                .enabled(e.isEnabled())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private ClusterNodePlan toDomain(ClusterNodePlanJpaEntity e) {
        return ClusterNodePlan.builder()
                .id(e.getId())
                .providerId(e.getProviderId())
                .planCode(e.getPlanCode())
                .displayName(e.getDisplayName())
                .tierType(NodeTierType.valueOf(e.getTierType()))
                .vcpu(e.getVcpu())
                .memoryGb(e.getMemoryGb())
                .diskGb(e.getDiskGb())
                .providerInstanceType(e.getProviderInstanceType())
                .costMonthlyUsd(e.getCostMonthlyUsd())
                .priceMonthlyUsd(e.getPriceMonthlyUsd())
                .priceHourlyUsd(e.getPriceHourlyUsd())
                .haFeeMonthlyUsd(e.getHaFeeMonthlyUsd())
                .haFeeHourlyUsd(e.getHaFeeHourlyUsd())
                .enabled(e.isEnabled())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private ProvisionedCluster toDomain(ProvisionedClusterJpaEntity e) {
        return ProvisionedCluster.builder()
                .id(e.getId())
                .clusterId(e.getClusterId())
                .orderId(e.getOrderId())
                .workspaceId(e.getWorkspaceId())
                .providerId(e.getProviderId())
                .regionId(e.getRegionId())
                .nodePlanId(e.getNodePlanId())
                .clusterName(e.getClusterName())
                .k8sVersion(e.getK8sVersion())
                .topologyMode(e.getTopologyMode())
                .clusterEngine(e.getClusterEngine())
                .securityProfile(e.getSecurityProfile())
                .provisionMode(e.getProvisionMode() != null && !e.getProvisionMode().isBlank() ? e.getProvisionMode() : "MANAGED")
                .ownerType(e.getOwnerType() != null && !e.getOwnerType().isBlank() ? e.getOwnerType() : "CUSTOMER")
                .encryptedSshPrivateKey(e.getEncryptedSshPrivateKey())
                .nodeCount(e.getNodeCount())
                .highAvailability(e.isHighAvailability())
                .billingCycle(BillingCycle.valueOf(e.getBillingCycle()))
                .status(ProvisionedClusterStatus.valueOf(e.getStatus()))
                .tfStateWorkspace(e.getTfStateWorkspace())
                .provisionedNodes(e.getProvisionedNodes())
                .lastBilledAt(e.getLastBilledAt())
                .billingStatus(e.getBillingStatus() != null ? e.getBillingStatus() : "ACTIVE")
                .paidUntil(e.getPaidUntil())
                .archivedAt(e.getArchivedAt())
                .archiveSnapshotRef(e.getArchiveSnapshotRef())
                .lastNotifiedStage(e.getLastNotifiedStage())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .destroyedAt(e.getDestroyedAt())
                .build();
    }

    private ProvisioningJob toDomain(ProvisioningJobJpaEntity e) {
        return ProvisioningJob.builder()
                .id(e.getId())
                .provisionedClusterId(e.getProvisionedClusterId())
                .action(ProvisioningAction.valueOf(e.getAction()))
                .status(ProvisioningJobStatus.valueOf(e.getStatus()))
                .inputVars(e.getInputVars())
                .outputLogs(e.getOutputLogs())
                .errorMessage(e.getErrorMessage())
                .startedAt(e.getStartedAt())
                .finishedAt(e.getFinishedAt())
                .build();
    }

    private ProviderInstanceType toDomain(ProviderInstanceTypeJpaEntity e) {
        return ProviderInstanceType.builder()
                .id(e.getId())
                .providerId(e.getProviderId())
                .instanceType(e.getInstanceType())
                .vcpu(e.getVcpu())
                .memoryGb(e.getMemoryGb())
                .tierType(NodeTierType.valueOf(e.getTierType()))
                .createdAt(e.getCreatedAt())
                .build();
    }

    private InfraMetro toDomain(InfraMetroJpaEntity e) {
        return InfraMetro.builder()
                .id(e.getId())
                .code(e.getCode())
                .displayName(e.getDisplayName())
                .countryCode(e.getCountryCode())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
