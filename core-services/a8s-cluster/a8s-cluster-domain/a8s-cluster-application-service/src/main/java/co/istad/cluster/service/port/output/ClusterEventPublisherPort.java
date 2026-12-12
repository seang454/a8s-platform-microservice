package co.istad.cluster.service.port.output;

import co.istad.cluster.domain.aggregate.ClusterAggregate;
import co.istad.cluster.service.dto.ClusterAlertPayload;

public interface ClusterEventPublisherPort {
    void publishClusterCreated(ClusterAggregate cluster);
    void publishClusterActivated(ClusterAggregate cluster);
    void publishClusterDegraded(ClusterAggregate cluster);
    void publishClusterDeleted(ClusterAggregate cluster);

    default void publishClusterAlertFired(ClusterAlertPayload payload) {}
    default void publishClusterAlertResolved(ClusterAlertPayload payload) {}
}
