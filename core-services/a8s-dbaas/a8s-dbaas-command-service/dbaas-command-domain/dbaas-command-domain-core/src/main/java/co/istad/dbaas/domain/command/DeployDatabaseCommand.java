package co.istad.dbaas.domain.command;

import co.istad.dbaas.domain.enums.DatabaseEngine;
import co.istad.dbaas.domain.enums.DatabaseTopology;
import co.istad.dbaas.domain.enums.ResourceProfile;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record DeployDatabaseCommand(
        @TargetAggregateIdentifier
        UUID deploymentId,
        UUID workspaceId,
        String name,
        DatabaseEngine engine,
        String version,
        DatabaseTopology topology,
        ResourceProfile profile,
        String storageSize
) {}
