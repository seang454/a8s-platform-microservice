package co.istad.workspace.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.workspace.domain.command.CreateWorkspaceCommand;
import co.istad.workspace.domain.command.DeleteWorkspaceCommand;
import co.istad.workspace.domain.command.UpdateWorkspaceQuotaCommand;
import co.istad.workspace.domain.enums.SubscriptionStatus;
import co.istad.workspace.domain.enums.SubscriptionTier;
import co.istad.workspace.domain.event.WorkspaceCreatedEvent;
import co.istad.workspace.domain.event.WorkspaceDeletedEvent;
import co.istad.workspace.domain.event.WorkspaceQuotaUpdatedEvent;
import co.istad.workspace.domain.valueobject.ResourceQuota;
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

@Aggregate(snapshotTriggerDefinition = "workspaceSnapshotTriggerDefinition")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Slf4j
public class WorkspaceAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID userUuid;
    private String name;
    private String namespace;
    private String serviceAccountName;
    private String storagePvcName;
    private String kubernetesCertificateSecretName;
    private String kubernetesGroupName;
    private String kubernetesUserName;
    private String grafanaFolderUid;
    private String grafanaDashboardUid;
    private String grafanaDashboardUrl;
    private Long gitlabUserId;
    private String gitlabUsername;
    private String gitlabWebUrl;
    private Long defectdojoUserId;
    private String defectdojoUsername;
    private Long defectdojoProductId;
    private String defectdojoApiTokenEncrypted;
    private ResourceQuota resourceQuota;
    private SubscriptionTier planTier;
    private SubscriptionStatus subscriptionStatus;
    private Instant createdAt;
    private Instant updatedAt;
    private boolean isDeleted;

    @CommandHandler
    public WorkspaceAggregate(CreateWorkspaceCommand command) {
        log.info("Handling CreateWorkspaceCommand for workspace ID: {}", command.workspaceId());
        Objects.requireNonNull(command.userUuid(), "User UUID required");
        Objects.requireNonNull(command.name(), "Workspace name required");
        Objects.requireNonNull(command.namespace(), "Namespace required");

        UUID wsId = command.workspaceId() != null ? command.workspaceId() : UUID.randomUUID();
        SubscriptionTier tier = command.planTier() != null ? command.planTier() : SubscriptionTier.FREE;

        WorkspaceCreatedEvent event = WorkspaceCreatedEvent.builder()
                .workspaceId(wsId)
                .userUuid(command.userUuid())
                .name(command.name())
                .namespace(command.namespace())
                .planTier(tier)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .resourceQuota(tier == SubscriptionTier.PRO ? ResourceQuota.proTier() : ResourceQuota.defaultFreeTier())
                .createdAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(UpdateWorkspaceQuotaCommand command) {
        log.info("Handling UpdateWorkspaceQuotaCommand for workspace ID: {}", command.workspaceId());
        Objects.requireNonNull(command.newQuota(), "New quota required");

        WorkspaceQuotaUpdatedEvent event = WorkspaceQuotaUpdatedEvent.builder()
                .workspaceId(this.id)
                .resourceQuota(command.newQuota())
                .updatedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(DeleteWorkspaceCommand command) {
        log.info("Handling DeleteWorkspaceCommand for workspace ID: {}", command.workspaceId());

        WorkspaceDeletedEvent event = WorkspaceDeletedEvent.builder()
                .workspaceId(this.id)
                .deletedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(WorkspaceCreatedEvent event) {
        this.id = event.workspaceId();
        this.userUuid = event.userUuid();
        this.name = event.name();
        this.namespace = event.namespace();
        this.planTier = event.planTier();
        this.subscriptionStatus = event.subscriptionStatus();
        this.resourceQuota = event.resourceQuota();
        this.createdAt = event.createdAt();
        this.updatedAt = event.createdAt();
        this.isDeleted = false;
    }

    @EventSourcingHandler
    public void on(WorkspaceQuotaUpdatedEvent event) {
        this.resourceQuota = event.resourceQuota();
        this.updatedAt = event.updatedAt();
    }

    @EventSourcingHandler
    public void on(WorkspaceDeletedEvent event) {
        this.isDeleted = true;
        this.updatedAt = event.deletedAt();
    }

    public static WorkspaceAggregate createNew(UUID userUuid, String name, String namespace, SubscriptionTier tier) {
        WorkspaceAggregate ws = new WorkspaceAggregate();
        ws.setId(UUID.randomUUID());
        ws.setUserUuid(Objects.requireNonNull(userUuid, "User UUID required"));
        ws.setName(Objects.requireNonNull(name, "Workspace name required"));
        ws.setNamespace(Objects.requireNonNull(namespace, "Namespace required"));
        ws.setPlanTier(tier != null ? tier : SubscriptionTier.FREE);
        ws.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        ws.setResourceQuota(ResourceQuota.defaultFreeTier());
        ws.setCreatedAt(Instant.now());
        ws.setUpdatedAt(Instant.now());
        ws.setDeleted(false);
        return ws;
    }
}
