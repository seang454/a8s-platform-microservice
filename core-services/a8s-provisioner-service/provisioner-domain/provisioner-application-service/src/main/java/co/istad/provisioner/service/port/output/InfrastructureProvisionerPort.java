package co.istad.provisioner.service.port.output;

import co.istad.provisioner.domain.enums.DriverType;
import co.istad.provisioner.domain.model.ClusterNodePlan;
import co.istad.provisioner.domain.model.InfraProvider;
import co.istad.provisioner.domain.model.InfraRegion;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.domain.model.ProvisioningExecutionResult;

import java.util.Map;
import java.util.function.Consumer;

/**
 * Hexagonal Output Port for any VM / Kubernetes Infrastructure Driver
 * (OpenTofu, Mock, Direct Cloud/Proxmox REST API, or Cluster API).
 */
public interface InfrastructureProvisionerPort {
    DriverType supportedDriver();

    ProvisioningExecutionResult provision(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars
    );

    default ProvisioningExecutionResult provision(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars,
            Consumer<String> logConsumer
    ) {
        return provision(provider, region, plan, cluster, inputVars);
    }

    ProvisioningExecutionResult scale(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars
    );

    default ProvisioningExecutionResult scale(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars,
            Consumer<String> logConsumer
    ) {
        return scale(provider, region, plan, cluster, inputVars);
    }

    ProvisioningExecutionResult destroy(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars
    );

    default ProvisioningExecutionResult destroy(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars,
            Consumer<String> logConsumer
    ) {
        return destroy(provider, region, plan, cluster, inputVars);
    }
}
