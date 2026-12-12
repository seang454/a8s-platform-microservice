package co.istad.provisioner.service.port.output;

import co.istad.provisioner.domain.model.ProvisionedCluster;

public interface ProvisioningEventPublisherPort {
    void publishClusterProvisioned(ProvisionedCluster cluster);
    void publishClusterProvisionFailed(ProvisionedCluster cluster, String reason);
    void publishClusterDestroyed(ProvisionedCluster cluster);
    void publishBillingStageNotification(ProvisionedCluster cluster, String stage, String message);
}
