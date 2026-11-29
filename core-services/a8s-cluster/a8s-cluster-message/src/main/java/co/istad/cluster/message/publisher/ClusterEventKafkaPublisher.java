package co.istad.cluster.message.publisher;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.service.port.output.ClusterEventPublisherPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ClusterEventKafkaPublisher implements ClusterEventPublisherPort {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public void publishClusterCreated(ClusterAggregate cluster) {
        sendSafely("CLUSTER_CREATED", cluster);
    }

    @Override
    public void publishClusterActivated(ClusterAggregate cluster) {
        sendSafely("CLUSTER_ACTIVATED", cluster);
    }

    @Override
    public void publishClusterDegraded(ClusterAggregate cluster) {
        sendSafely("CLUSTER_DEGRADED", cluster);
    }

    @Override
    public void publishClusterDeleted(ClusterAggregate cluster) {
        sendSafely("CLUSTER_DELETED", cluster);
    }

    private void sendSafely(String eventType, ClusterAggregate cluster) {
        try {
            A8sEvent<ClusterAggregate> event = new A8sEvent<>(eventType, cluster.getId(), cluster);
            log.info("Publishing {} event for cluster ID: {}", eventType, cluster.getId());
            kafkaTemplate.send(A8sKafkaTopics.CLUSTER_EVENTS, cluster.getId().toString(), event);
        } catch (Exception ex) {
            log.warn("Failed to publish {} event for cluster {}: {}", eventType, cluster.getId(), ex.getMessage());
        }
    }
}
