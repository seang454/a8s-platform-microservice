package co.istad.monitoring.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record AlertRuleToggledEvent(
        UUID ruleId,
        boolean enabled,
        Instant updatedAt
) {}
