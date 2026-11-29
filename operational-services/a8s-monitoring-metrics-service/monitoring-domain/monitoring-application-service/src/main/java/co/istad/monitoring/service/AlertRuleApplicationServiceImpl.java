package co.istad.monitoring.service;

import co.istad.monitoring.domain.aggregate.AlertRuleAggregate;
import co.istad.monitoring.service.port.input.CreateAlertRuleUseCase;
import co.istad.monitoring.service.port.input.GetAlertRuleUseCase;
import co.istad.monitoring.service.port.output.AlertRuleRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AlertRuleApplicationServiceImpl implements CreateAlertRuleUseCase, GetAlertRuleUseCase {

    private final AlertRuleRepositoryPort repositoryPort;

    @Override
    public AlertRuleAggregate createAlertRule(CreateAlertRuleCommand command) {
        AlertRuleAggregate rule = AlertRuleAggregate.createNew(
                command.clusterId(),
                command.workspaceId(),
                command.name(),
                command.metric(),
                command.comparisonOperator(),
                command.threshold(),
                command.severity()
        );
        return repositoryPort.save(rule);
    }

    @Override
    public Optional<AlertRuleAggregate> getAlertRuleById(UUID id) {
        return repositoryPort.findById(id);
    }

    @Override
    public List<AlertRuleAggregate> getAlertRulesByWorkspaceId(UUID workspaceId) {
        return repositoryPort.findAllByWorkspaceId(workspaceId);
    }

    @Override
    public List<AlertRuleAggregate> getAlertRulesByClusterId(UUID clusterId) {
        return repositoryPort.findAllByClusterId(clusterId);
    }
}
