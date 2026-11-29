package co.istad.monitoring.application.dto;

import co.istad.monitoring.domain.aggregate.AlertRuleAggregate;

import java.time.Instant;
import java.util.UUID;

public record AlertRuleResponse(
        UUID id,
        UUID clusterId,
        UUID workspaceId,
        String ruleName,
        String metricName,
        String comparisonOperator,
        double threshold,
        int durationMinutes,
        String severity,
        boolean enabled,
        Instant createdAt
) {
    public static AlertRuleResponse fromDomain(AlertRuleAggregate a) {
        return new AlertRuleResponse(
                a.getId(),
                a.getClusterId(),
                a.getWorkspaceId(),
                a.getRuleName(),
                a.getMetricName(),
                a.getComparisonOperator(),
                a.getThreshold(),
                a.getDurationMinutes(),
                a.getSeverity(),
                a.isEnabled(),
                a.getCreatedAt()
        );
    }
}
