package co.istad.security.application.dto;

import java.time.Instant;
import java.util.UUID;

public record ImageScanFindingResponse(
        UUID id,
        UUID jobId,
        String vulnerabilityId,
        String pkgName,
        String installedVersion,
        String fixedVersion,
        String severity,
        String title,
        String description,
        String primaryUrl,
        Instant detectedAt
) {}
