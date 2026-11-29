package co.istad.monitoring.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record CreateAlertRuleCommand(
        @TargetAggregateIdentifier
        UUID ruleId,
        UUID clusterId,
        UUID workspaceId,
        String ruleName,
        String metricName,
        String comparisonOperator,
        double threshold,
        int durationMinutes,
        String severity
) {}
