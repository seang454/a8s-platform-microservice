package co.istad.dbaas.service.port.input;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Input Port for deploying and managing HA Database Clusters via GitOps (db-cluster-gitops + argocd-agent).
 */
public interface GitOpsDbClusterUseCase {

    Map<String, Object> deployClusterDatabase(String namespace, Map<String, Object> payload);

    List<Map<String, Object>> listClusters(String namespace);

    Optional<Map<String, Object>> getCluster(String namespace, String clusterId);

    Map<String, Object> deleteClusterDatabase(String namespace, String clusterId, String targetClusterNameOverride);
}
