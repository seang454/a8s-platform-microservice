package co.istad.dbaas.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TriggerBackupRunRequest(
        @NotNull(message = "Policy ID is required")
        UUID policyId,

        @NotBlank(message = "Trigger type is required")
        String triggerType
) {}
