package co.istad.cluster.service.dto;

import java.util.UUID;

public record ArgoCdAgentStatusInfo(
        UUID clusterId,
        boolean argocdInstalled,
        boolean agentDeployed,
        boolean agentReady,
        String status,
        String principalAddress,
        String agentMode,
        String message
) {}
