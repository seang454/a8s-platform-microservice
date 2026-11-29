package co.istad.security.application.dto;

import co.istad.security.domain.enums.ScannerType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record TriggerSecurityScanRequest(
        @NotNull(message = "Project ID is required")
        UUID projectId,
        @NotBlank(message = "Container image is required")
        String containerImage,
        ScannerType scannerType
) {}
