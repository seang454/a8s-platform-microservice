package co.istad.cluster.service.port.input;

import java.util.UUID;

public interface DeleteClusterUseCase {
    void deleteCluster(UUID clusterId);
}
