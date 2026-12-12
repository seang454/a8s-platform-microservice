package co.istad.cluster.service.port.output;

import java.util.UUID;

public interface ClusterAgentPort {
    boolean dispatchTeardown(UUID clusterId);
    default void appendLog(UUID clusterId, String message) {}
}
