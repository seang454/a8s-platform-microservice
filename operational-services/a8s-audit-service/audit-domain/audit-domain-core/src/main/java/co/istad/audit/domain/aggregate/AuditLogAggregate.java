package co.istad.audit.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.audit.domain.command.RecordAuditLogCommand;
import co.istad.audit.domain.event.AuditLogRecordedEvent;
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
public class AuditLogAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID userUuid;
    private String userEmail;
    private UUID workspaceId;
    private String action;
    private String resourceType;
    private String resourceId;
    private String clientIp;
    private String userAgent;
    private String detailsJson;
    private boolean success;
    private Instant timestamp;

    @CommandHandler
    public AuditLogAggregate(RecordAuditLogCommand command) {
        log.info("Handling RecordAuditLogCommand for audit ID: {}", command.auditId());
        Objects.requireNonNull(command.userUuid(), "User UUID required");
        Objects.requireNonNull(command.action(), "Action required");

        UUID aId = command.auditId() != null ? command.auditId() : UUID.randomUUID();

        AuditLogRecordedEvent event = AuditLogRecordedEvent.builder()
                .auditId(aId)
                .userUuid(command.userUuid())
                .userEmail(command.userEmail())
                .workspaceId(command.workspaceId())
                .action(command.action())
                .resourceType(command.resourceType())
                .resourceId(command.resourceId())
                .clientIp(command.clientIp())
                .userAgent(command.userAgent())
                .detailsJson(command.detailsJson())
                .success(command.success())
                .timestamp(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(AuditLogRecordedEvent event) {
        this.id = event.auditId();
        this.userUuid = event.userUuid();
        this.userEmail = event.userEmail();
        this.workspaceId = event.workspaceId();
        this.action = event.action();
        this.resourceType = event.resourceType();
        this.resourceId = event.resourceId();
        this.clientIp = event.clientIp();
        this.userAgent = event.userAgent();
        this.detailsJson = event.detailsJson();
        this.success = event.success();
        this.timestamp = event.timestamp();
    }

    public static AuditLogAggregate createRecord(
            UUID userUuid, String email, UUID workspaceId, String action, String resourceType, String resourceId, boolean success, String detailsJson
    ) {
        AuditLogAggregate a = new AuditLogAggregate();
        a.setId(UUID.randomUUID());
        a.setUserUuid(Objects.requireNonNull(userUuid, "User UUID required"));
        a.setUserEmail(email);
        a.setWorkspaceId(workspaceId);
        a.setAction(Objects.requireNonNull(action, "Action required"));
        a.setResourceType(resourceType);
        a.setResourceId(resourceId);
        a.setSuccess(success);
        a.setDetailsJson(detailsJson);
        a.setTimestamp(Instant.now());
        return a;
    }
}
