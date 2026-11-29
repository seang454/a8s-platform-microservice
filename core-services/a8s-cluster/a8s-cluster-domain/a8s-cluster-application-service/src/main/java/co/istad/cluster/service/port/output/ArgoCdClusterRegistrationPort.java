package co.istad.cluster.service.port.output;

import co.istad.cluster.domain.aggregate.ClusterAggregate;

public interface ArgoCdClusterRegistrationPort {

    /**
     * Registers an external/imported Kubernetes cluster into the central Argo CD instance.
     *
     * @param cluster the cluster aggregate containing API server endpoint and credentials
     */
    void registerClusterInArgoCd(ClusterAggregate cluster);

    /**
     * Unregisters/removes the cluster from Argo CD when deleted.
     *
     * @param cluster the cluster aggregate to remove
     */
    void unregisterClusterFromArgoCd(ClusterAggregate cluster);
}
