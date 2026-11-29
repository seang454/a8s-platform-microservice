package co.istad.monitoring.service.port.input;

import co.istad.monitoring.domain.aggregate.AlertRuleAggregate;

import java.util.UUID;

public interface CreateAlertRuleUseCase {
    AlertRuleAggregate createAlertRule(CreateAlertRuleCommand command);

    record CreateAlertRuleCommand(
            UUID clusterId,
            UUID workspaceId,
            String name,
            String metric,
            String comparisonOperator,
            double threshold,
            String severity
    ) {}
}
