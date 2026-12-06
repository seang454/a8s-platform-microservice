package co.istad.cluster.service.dto;

import java.util.UUID;

public record ArgoCdPortForwardInfo(
        UUID clusterId,
        boolean active,
        int localPort,
        String url,
        String username,
        String password,
        String kubectlCommand,
        String message
) {}
