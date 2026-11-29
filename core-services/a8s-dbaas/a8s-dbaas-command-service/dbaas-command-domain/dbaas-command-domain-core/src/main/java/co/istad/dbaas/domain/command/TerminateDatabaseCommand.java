package co.istad.dbaas.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record TerminateDatabaseCommand(
        @TargetAggregateIdentifier
        UUID deploymentId
) {}
