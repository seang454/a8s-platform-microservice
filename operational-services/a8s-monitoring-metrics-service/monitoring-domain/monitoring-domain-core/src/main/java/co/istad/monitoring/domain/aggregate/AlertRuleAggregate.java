package co.istad.monitoring.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.monitoring.domain.command.CreateAlertRuleCommand;
import co.istad.monitoring.domain.command.ToggleAlertRuleCommand;
import co.istad.monitoring.domain.event.AlertRuleCreatedEvent;
import co.istad.monitoring.domain.event.AlertRuleToggledEvent;
import lombok.*;
import lombok.experimental.SuperBuilder;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Aggregate
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Slf4j
public class AlertRuleAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID clusterId;
    private UUID workspaceId;
    private String ruleName;
    private String metricName;
    private String comparisonOperator;
    private double threshold;
    private int durationMinutes;
    private String severity;
    private boolean enabled;
    private Instant createdAt;
    private Instant updatedAt;

    @CommandHandler
    public AlertRuleAggregate(CreateAlertRuleCommand command) {
        log.info("Handling CreateAlertRuleCommand for rule ID: {}", command.ruleId());
        Objects.requireNonNull(command.ruleName(), "Rule name required");
        Objects.requireNonNull(command.metricName(), "Metric name required");

        UUID rId = command.ruleId() != null ? command.ruleId() : UUID.randomUUID();

        AlertRuleCreatedEvent event = AlertRuleCreatedEvent.builder()
                .ruleId(rId)
                .clusterId(command.clusterId())
                .workspaceId(command.workspaceId())
                .ruleName(command.ruleName())
                .metricName(command.metricName())
                .comparisonOperator(command.comparisonOperator() != null ? command.comparisonOperator() : ">=")
                .threshold(command.threshold())
                .durationMinutes(command.durationMinutes() > 0 ? command.durationMinutes() : 5)
                .severity(command.severity() != null ? command.severity() : "WARNING")
                .enabled(true)
                .createdAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(ToggleAlertRuleCommand command) {
        log.info("Handling ToggleAlertRuleCommand for rule ID: {}", command.ruleId());

        AlertRuleToggledEvent event = AlertRuleToggledEvent.builder()
                .ruleId(this.id)
                .enabled(command.enabled())
                .updatedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(AlertRuleCreatedEvent event) {
        this.id = event.ruleId();
        this.clusterId = event.clusterId();
        this.workspaceId = event.workspaceId();
        this.ruleName = event.ruleName();
        this.metricName = event.metricName();
        this.comparisonOperator = event.comparisonOperator();
        this.threshold = event.threshold();
        this.durationMinutes = event.durationMinutes();
        this.severity = event.severity();
        this.enabled = event.enabled();
        this.createdAt = event.createdAt();
        this.updatedAt = event.createdAt();
    }

    @EventSourcingHandler
    public void on(AlertRuleToggledEvent event) {
        this.enabled = event.enabled();
        this.updatedAt = event.updatedAt();
    }

    public static AlertRuleAggregate createNew(
            UUID clusterId, UUID workspaceId, String name, String metric, String op, double threshold, String severity
    ) {
        AlertRuleAggregate a = new AlertRuleAggregate();
        a.setId(UUID.randomUUID());
        a.setClusterId(clusterId);
        a.setWorkspaceId(workspaceId);
        a.setRuleName(Objects.requireNonNull(name, "Rule name required"));
        a.setMetricName(Objects.requireNonNull(metric, "Metric required"));
        a.setComparisonOperator(op != null ? op : ">=");
        a.setThreshold(threshold);
        a.setDurationMinutes(5);
        a.setSeverity(severity != null ? severity : "WARNING");
        a.setEnabled(true);
        a.setCreatedAt(Instant.now());
        a.setUpdatedAt(Instant.now());
        return a;
    }
}
