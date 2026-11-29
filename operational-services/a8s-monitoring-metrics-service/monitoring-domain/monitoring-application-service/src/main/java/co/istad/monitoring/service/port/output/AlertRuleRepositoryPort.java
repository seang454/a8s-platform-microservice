package co.istad.monitoring.service.port.output;

import co.istad.monitoring.domain.aggregate.AlertRuleAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AlertRuleRepositoryPort {
    AlertRuleAggregate save(AlertRuleAggregate aggregate);
    Optional<AlertRuleAggregate> findById(UUID id);
    List<AlertRuleAggregate> findAllByWorkspaceId(UUID workspaceId);
    List<AlertRuleAggregate> findAllByClusterId(UUID clusterId);
    void deleteById(UUID id);
}
