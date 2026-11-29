package co.istad.cluster.application.dto;

import java.util.UUID;

public record ClusterHealthResponse(
        UUID clusterId,
        String status,
        int nodeCount,
        String kubernetesVersion,
        boolean reachable,
        String message
) {}
