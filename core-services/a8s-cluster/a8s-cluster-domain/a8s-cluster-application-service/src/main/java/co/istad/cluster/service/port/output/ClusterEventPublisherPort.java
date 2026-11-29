package co.istad.cluster.service.port.output;

import co.istad.cluster.domain.aggregate.ClusterAggregate;

public interface ClusterEventPublisherPort {
    void publishClusterCreated(ClusterAggregate cluster);
    void publishClusterActivated(ClusterAggregate cluster);
    void publishClusterDegraded(ClusterAggregate cluster);
    void publishClusterDeleted(ClusterAggregate cluster);
}
