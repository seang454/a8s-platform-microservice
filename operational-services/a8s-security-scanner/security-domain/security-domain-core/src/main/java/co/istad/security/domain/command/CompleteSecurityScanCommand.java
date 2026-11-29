package co.istad.security.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record CompleteSecurityScanCommand(
        @TargetAggregateIdentifier
        UUID scanJobId,
        int criticalVulnerabilities,
        int highVulnerabilities,
        int mediumVulnerabilities,
        int lowVulnerabilities
) {}
