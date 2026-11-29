package co.istad.dbaas.domain.event;

import co.istad.a8scommoncore.domain.DomainEvent;
import co.istad.dbaas.domain.enums.DatabaseEngine;
import co.istad.dbaas.domain.enums.DatabaseStatus;
import co.istad.dbaas.domain.enums.DatabaseTopology;
import co.istad.dbaas.domain.enums.ResourceProfile;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record DatabaseDeployedEvent(
        UUID deploymentId,
        UUID workspaceId,
        String name,
        DatabaseEngine engine,
        String version,
        DatabaseTopology topology,
        ResourceProfile profile,
        String storageSize,
        DatabaseStatus status,
        Instant deployedAt
) implements DomainEvent {}
