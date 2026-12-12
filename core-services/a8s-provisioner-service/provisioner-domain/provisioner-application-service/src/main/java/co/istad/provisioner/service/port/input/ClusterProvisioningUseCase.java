package co.istad.provisioner.service.port.input;

import co.istad.provisioner.domain.model.ProvisionClusterSpec;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.domain.model.ProvisioningJob;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClusterProvisioningUseCase {
    ProvisionedCluster requestProvision(ProvisionClusterSpec spec);
    ProvisionedCluster scaleCluster(UUID clusterId, int targetNodeCount);
    ProvisionedCluster destroyCluster(UUID clusterId);
    ProvisionedCluster promoteFreshClusterToManaged(UUID sourceClusterId, UUID targetClusterId);
    void purgeClusterRecord(UUID clusterId);
    Optional<ProvisionedCluster> getProvisionedCluster(UUID clusterId);
    Optional<String> getDecryptedSshPrivateKey(UUID clusterId, UUID callerUserId, boolean isAdmin);
    List<ProvisionedCluster> listProvisionedClusters();
    List<ProvisionedCluster> listProvisionedClustersByWorkspace(UUID workspaceId);
    List<ProvisioningJob> listJobsForCluster(UUID clusterId);
}
