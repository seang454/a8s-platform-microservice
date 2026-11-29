package co.istad.monitoring.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record ToggleAlertRuleCommand(
        @TargetAggregateIdentifier
        UUID ruleId,
        boolean enabled
) {}
