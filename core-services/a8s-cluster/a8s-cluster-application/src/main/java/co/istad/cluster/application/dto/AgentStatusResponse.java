package co.istad.cluster.application.dto;

import java.util.List;
import java.util.UUID;

public record AgentStatusResponse(
        UUID clusterId,
        String name,
        String status,
        boolean connected,
        String apiServerEndpoint,
        String defaultIngressDomain,
        List<String> logs
) {}
