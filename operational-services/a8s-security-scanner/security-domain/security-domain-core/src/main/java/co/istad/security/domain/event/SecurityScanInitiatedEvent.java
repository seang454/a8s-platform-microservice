package co.istad.security.domain.event;

import co.istad.security.domain.enums.ScanStatus;
import co.istad.security.domain.enums.ScannerType;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record SecurityScanInitiatedEvent(
        UUID scanJobId,
        UUID projectId,
        String containerImage,
        ScannerType scannerType,
        ScanStatus status,
        Instant startedAt
) {}
