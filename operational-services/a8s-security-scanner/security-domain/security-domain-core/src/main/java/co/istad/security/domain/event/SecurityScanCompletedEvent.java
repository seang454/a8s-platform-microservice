package co.istad.security.domain.event;

import co.istad.security.domain.enums.ScanStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record SecurityScanCompletedEvent(
        UUID scanJobId,
        int criticalVulnerabilities,
        int highVulnerabilities,
        int mediumVulnerabilities,
        int lowVulnerabilities,
        ScanStatus status,
        Instant finishedAt
) {}
