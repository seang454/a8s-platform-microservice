package co.istad.cluster.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record DegradeClusterCommand(
        @TargetAggregateIdentifier
        UUID clusterId,
        String reason
) {}
