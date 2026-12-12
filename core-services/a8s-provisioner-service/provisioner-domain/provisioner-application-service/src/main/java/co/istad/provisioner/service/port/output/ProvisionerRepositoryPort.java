package co.istad.provisioner.service.port.output;

import co.istad.provisioner.domain.model.ClusterNodePlan;
import co.istad.provisioner.domain.model.InfraMetro;
import co.istad.provisioner.domain.model.InfraProvider;
import co.istad.provisioner.domain.model.InfraRegion;
import co.istad.provisioner.domain.model.ProviderInstanceType;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.domain.model.ProvisioningJob;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProvisionerRepositoryPort {
    InfraProvider saveProvider(InfraProvider provider);
    Optional<InfraProvider> findProviderById(UUID id);
    Optional<InfraProvider> findProviderByCode(String code);
    List<InfraProvider> findAllProviders(boolean onlyEnabled);
    void deleteProviderById(UUID id);

    InfraRegion saveRegion(InfraRegion region);
    Optional<InfraRegion> findRegionById(UUID id);
    Optional<InfraRegion> findRegionByProviderAndCode(UUID providerId, String code);
    List<InfraRegion> findRegionsByProvider(UUID providerId, boolean onlyEnabled);
    void deleteRegionById(UUID id);

    ClusterNodePlan saveNodePlan(ClusterNodePlan plan);
    Optional<ClusterNodePlan> findNodePlanById(UUID id);
    Optional<ClusterNodePlan> findNodePlanByCode(String planCode);
    List<ClusterNodePlan> findNodePlans(UUID providerId, boolean onlyEnabled);
    void deleteNodePlanById(UUID id);

    ProviderInstanceType saveInstanceType(ProviderInstanceType instanceType);
    List<ProviderInstanceType> findInstanceTypes(UUID providerId);
    void deleteInstanceTypeById(UUID id);

    InfraMetro saveMetro(InfraMetro metro);
    Optional<InfraMetro> findMetroByCode(String code);
    List<InfraMetro> findAllMetros();
    void deleteMetroById(UUID id);

    ProvisionedCluster saveCluster(ProvisionedCluster cluster);
    Optional<ProvisionedCluster> findClusterByClusterId(UUID clusterId);
    List<ProvisionedCluster> findAllClusters();
    List<ProvisionedCluster> findClustersByWorkspaceId(UUID workspaceId);
    void deleteClusterByClusterId(UUID clusterId);

    ProvisioningJob saveJob(ProvisioningJob job);
    List<ProvisioningJob> findJobsByProvisionedClusterId(UUID provisionedClusterId);
    void deleteJobsByProvisionedClusterId(UUID provisionedClusterId);
}
