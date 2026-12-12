package co.istad.provisioner.infrastructure.adapter;

import co.istad.provisioner.domain.enums.DriverType;
import co.istad.provisioner.domain.model.ClusterNodePlan;
import co.istad.provisioner.domain.model.InfraProvider;
import co.istad.provisioner.domain.model.InfraRegion;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.domain.model.ProvisioningExecutionResult;
import co.istad.provisioner.service.port.output.InfrastructureProvisionerPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Zero-cost Dry-Run / Mock Provisioner Adapter for local development and testing
 * the full Buy -> Pay -> Kafka -> Provision -> Scale -> Destroy flow without cloud spend.
 */
@Component
@Slf4j
public class MockInfrastructureProvisionerAdapter implements InfrastructureProvisionerPort {

    @Override
    public DriverType supportedDriver() {
        return DriverType.MOCK;
    }

    @Override
    public ProvisioningExecutionResult provision(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars
    ) {
        log.info("[MOCK] Provisioning cluster '{}' ({}x {} in {}/{})",
                cluster.getClusterName(), cluster.getNodeCount(), plan.getPlanCode(), provider.getCode(), region.getCode());
        List<Map<String, Object>> nodes = simulateNodes(cluster, region.getCode(), plan.getProviderInstanceType());
        String logs = "[MOCK] Initialized workspace " + cluster.getTfStateWorkspace() + "\n"
                + "[MOCK] Created " + nodes.size() + " virtual node(s) with K8s " + cluster.getK8sVersion() + "\n"
                + "[MOCK] Injected cloud-init (K3s + a8s-agent)\n"
                + "[MOCK] Apply complete! Resources: " + nodes.size() + " added.";
        return new ProvisioningExecutionResult(true, cluster.getTfStateWorkspace(), nodes, logs, null);
    }

    @Override
    public ProvisioningExecutionResult scale(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars
    ) {
        log.info("[MOCK] Scaling cluster '{}' to {} node(s)", cluster.getClusterName(), cluster.getNodeCount());
        List<Map<String, Object>> nodes = simulateNodes(cluster, region.getCode(), plan.getProviderInstanceType());
        String logs = "[MOCK] Scaled cluster '" + cluster.getClusterName() + "' to " + nodes.size() + " node(s).";
        return new ProvisioningExecutionResult(true, cluster.getTfStateWorkspace(), nodes, logs, null);
    }

    @Override
    public ProvisioningExecutionResult destroy(
            InfraProvider provider,
            InfraRegion region,
            ClusterNodePlan plan,
            ProvisionedCluster cluster,
            Map<String, Object> inputVars
    ) {
        log.info("[MOCK] Destroying cluster '{}'", cluster.getClusterName());
        String logs = "[MOCK] Destroyed all resources for workspace " + cluster.getTfStateWorkspace() + ".";
        return new ProvisioningExecutionResult(true, cluster.getTfStateWorkspace(), List.of(), logs, null);
    }

    private List<Map<String, Object>> simulateNodes(ProvisionedCluster cluster, String regionCode, String instanceType) {
        List<Map<String, Object>> nodes = new ArrayList<>();
        for (int i = 1; i <= cluster.getNodeCount(); i++) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("vmId", "mock-vm-" + cluster.getClusterId().toString().substring(0, 8) + "-" + i);
            node.put("hostname", cluster.getClusterName() + "-node-" + i);
            node.put("region", regionCode);
            node.put("instanceType", instanceType);
            node.put("privateIp", "10.240.0." + (10 + i));
            node.put("role", i == 1 || cluster.isHighAvailability() ? "control-plane" : "worker");
            nodes.add(node);
        }
        return nodes;
    }
}
