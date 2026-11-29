package co.istad.secret.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateSecretReferenceRequest(
        @NotNull(message = "Workspace ID is required")
        UUID workspaceId,
        @NotBlank(message = "Secret key is required")
        String secretKey,
        @NotBlank(message = "Vault path is required")
        String vaultPath,
        String description
) {}
