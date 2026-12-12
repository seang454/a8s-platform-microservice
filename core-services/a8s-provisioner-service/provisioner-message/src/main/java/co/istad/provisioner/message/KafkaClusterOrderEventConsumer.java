package co.istad.provisioner.message;

import co.istad.provisioner.domain.model.ProvisionClusterSpec;
import co.istad.provisioner.service.port.input.ClusterProvisioningUseCase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Listens to a8s.billing.events for Dedicated Kubernetes Cluster Order lifecycle events:
 * - CLUSTER_ORDER_PAID       -> triggers automated VM + WireGuard + K3s/K8s provisioning
 * - CLUSTER_ORDER_TERMINATED -> triggers automated tofu destroy (0 idle cost)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class KafkaClusterOrderEventConsumer {

    private final ClusterProvisioningUseCase provisioningUseCase;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @KafkaListener(topics = "a8s.billing.events", groupId = "a8s-provisioner-service", autoStartup = "${a8s.provisioner.kafka-consumer-enabled:true}")
    public void onBillingEvent(String rawPayload) {
        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            String eventType = root.path("eventType").asText("");
            if ("CLUSTER_ORDER_PAID".equalsIgnoreCase(eventType)) {
                JsonNode specNode = root.path("spec");
                if (!specNode.isMissingNode() && !specNode.isNull()) {
                    ProvisionClusterSpec spec = objectMapper.treeToValue(specNode, ProvisionClusterSpec.class);
                    if (spec.clusterId() != null && provisioningUseCase.getProvisionedCluster(spec.clusterId()).isEmpty()) {
                        log.info("Received CLUSTER_ORDER_PAID for cluster {} -> launching automated provisioning", spec.clusterId());
                        provisioningUseCase.requestProvision(spec);
                    }
                }
            } else if ("CLUSTER_ORDER_TERMINATED".equalsIgnoreCase(eventType)) {
                String clusterIdStr = root.path("clusterId").asText("");
                if (!clusterIdStr.isBlank()) {
                    UUID clusterId = UUID.fromString(clusterIdStr);
                    log.info("Received CLUSTER_ORDER_TERMINATED for cluster {} -> launching tofu destroy", clusterId);
                    provisioningUseCase.destroyCluster(clusterId);
                }
            }
        } catch (Exception ex) {
            log.warn("Ignored/failed handling billing event on a8s.billing.events: {}", ex.getMessage());
        }
    }
}
