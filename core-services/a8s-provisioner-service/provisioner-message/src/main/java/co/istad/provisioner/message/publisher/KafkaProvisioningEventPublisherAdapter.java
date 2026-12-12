package co.istad.provisioner.message.publisher;

import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.service.port.output.ProvisioningEventPublisherPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class KafkaProvisioningEventPublisherAdapter implements ProvisioningEventPublisherPort {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public void publishClusterProvisioned(ProvisionedCluster cluster) {
        publish("CLUSTER_PROVISIONED", cluster, null);
    }

    @Override
    public void publishClusterProvisionFailed(ProvisionedCluster cluster, String reason) {
        publish("CLUSTER_PROVISION_FAILED", cluster, reason);
    }

    @Override
    public void publishClusterDestroyed(ProvisionedCluster cluster) {
        publish("CLUSTER_DESTROYED", cluster, null);
    }

    @Override
    public void publishBillingStageNotification(ProvisionedCluster cluster, String stage, String message) {
        publish("CLUSTER_BILLING_" + stage, cluster, message);
    }

    private void publish(String eventType, ProvisionedCluster cluster, String errorMessage) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventType", eventType);
        payload.put("clusterId", cluster.getClusterId().toString());
        if (cluster.getOrderId() != null) {
            payload.put("orderId", cluster.getOrderId().toString());
        }
        payload.put("workspaceId", cluster.getWorkspaceId().toString());
        payload.put("clusterName", cluster.getClusterName());
        payload.put("status", cluster.getStatus().name());
        payload.put("nodeCount", cluster.getNodeCount());
        payload.put("billingCycle", cluster.getBillingCycle().name());
        if (errorMessage != null) {
            payload.put("errorMessage", errorMessage);
        }
        payload.put("timestamp", Instant.now().toString());

        try {
            kafkaTemplate.send(A8sKafkaTopics.CLUSTER_EVENTS, cluster.getClusterId().toString(), payload);
            log.info("Published {} to {} for cluster {}", eventType, A8sKafkaTopics.CLUSTER_EVENTS, cluster.getClusterId());
        } catch (Exception ex) {
            log.warn("Failed publishing {} for cluster {}: {}", eventType, cluster.getClusterId(), ex.getMessage());
        }
    }
}
