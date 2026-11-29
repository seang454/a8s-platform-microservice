package co.istad.monitoring.service.port.input;

import co.istad.monitoring.domain.aggregate.AlertRuleAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetAlertRuleUseCase {
    Optional<AlertRuleAggregate> getAlertRuleById(UUID id);
    List<AlertRuleAggregate> getAlertRulesByWorkspaceId(UUID workspaceId);
    List<AlertRuleAggregate> getAlertRulesByClusterId(UUID clusterId);
}
