package co.istad.security.domain.command;

import co.istad.security.domain.enums.ScannerType;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record InitiateSecurityScanCommand(
        @TargetAggregateIdentifier
        UUID scanJobId,
        UUID projectId,
        String containerImage,
        ScannerType scannerType
) {}
