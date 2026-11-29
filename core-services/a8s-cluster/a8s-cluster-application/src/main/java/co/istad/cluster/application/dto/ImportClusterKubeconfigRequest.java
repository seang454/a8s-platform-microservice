package co.istad.cluster.application.dto;

import java.util.UUID;

public record ImportClusterKubeconfigRequest(
        UUID workspaceId,
        String name,
        String kubeconfigRaw,
        String defaultIngressDomain
) {}
