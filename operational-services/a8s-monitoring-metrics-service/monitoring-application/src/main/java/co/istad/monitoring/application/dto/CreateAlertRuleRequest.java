package co.istad.monitoring.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateAlertRuleRequest(
        UUID clusterId,
        @NotNull(message = "Workspace ID is required")
        UUID workspaceId,
        @NotBlank(message = "Rule name is required")
        String name,
        @NotBlank(message = "Metric name is required")
        String metric,
        String comparisonOperator,
        double threshold,
        String severity
) {}
