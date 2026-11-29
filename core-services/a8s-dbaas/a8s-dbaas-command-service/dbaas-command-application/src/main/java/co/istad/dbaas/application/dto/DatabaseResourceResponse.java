package co.istad.dbaas.application.dto;

import java.util.UUID;

public record DatabaseResourceResponse(
        UUID id,
        UUID deploymentId,
        int cpuMillicores,
        int memoryMb,
        int storageGb,
        String storageClass
) {}
