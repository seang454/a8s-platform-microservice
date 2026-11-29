package co.istad.security.application.dto;

import co.istad.security.domain.aggregate.SecurityScanJobAggregate;
import co.istad.security.domain.enums.ScanStatus;
import co.istad.security.domain.enums.ScannerType;

import java.time.Instant;
import java.util.UUID;

public record SecurityScanJobResponse(
        UUID id,
        UUID projectId,
        String containerImage,
        ScannerType scannerType,
        ScanStatus status,
        int criticalVulnerabilities,
        int highVulnerabilities,
        int mediumVulnerabilities,
        int lowVulnerabilities,
        Instant startedAt,
        Instant finishedAt
) {
    public static SecurityScanJobResponse fromDomain(SecurityScanJobAggregate a) {
        return new SecurityScanJobResponse(
                a.getId(),
                a.getProjectId(),
                a.getContainerImage(),
                a.getScannerType(),
                a.getStatus(),
                a.getCriticalVulnerabilities(),
                a.getHighVulnerabilities(),
                a.getMediumVulnerabilities(),
                a.getLowVulnerabilities(),
                a.getStartedAt(),
                a.getFinishedAt()
        );
    }
}
