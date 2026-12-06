package co.istad.cluster.application.dto;

import java.util.UUID;

public record AgentClusterResponse(
        UUID id,
        UUID workspaceId,
        String name,
        String provider,
        String status,
        String environment,
        String defaultIngressDomain,
        String storageProvider,
        String connectionMode,
        String ownershipType,
        String agentToken,
        String installCommand,
        String manifestUrl
) {}
