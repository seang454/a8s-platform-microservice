package co.istad.monitoring.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record AlertRuleCreatedEvent(
        UUID ruleId,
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
) {}
