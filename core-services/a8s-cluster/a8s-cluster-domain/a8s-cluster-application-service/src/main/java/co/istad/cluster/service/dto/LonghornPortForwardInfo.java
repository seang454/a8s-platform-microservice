package co.istad.cluster.service.dto;

import java.util.UUID;

public record LonghornPortForwardInfo(
        UUID clusterId,
        boolean active,
        int localPort,
        String url,
        String ingressUrl,
        String kubectlCommand,
        String message
) {}
