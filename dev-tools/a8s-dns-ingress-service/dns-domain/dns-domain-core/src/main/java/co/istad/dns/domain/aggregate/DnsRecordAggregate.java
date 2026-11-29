package co.istad.dns.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.dns.domain.command.CreateDnsRecordCommand;
import co.istad.dns.domain.command.DeleteDnsRecordCommand;
import co.istad.dns.domain.enums.DnsRecordType;
import co.istad.dns.domain.event.DnsRecordCreatedEvent;
import co.istad.dns.domain.event.DnsRecordDeletedEvent;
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
public class DnsRecordAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID workspaceId;
    private UUID clusterId;
    private String hostname;
    private DnsRecordType recordType;
    private String targetValue;
    private int ttl;
    private boolean proxied;
    private boolean isDeleted;
    private Instant createdAt;
    private Instant updatedAt;

    @CommandHandler
    public DnsRecordAggregate(CreateDnsRecordCommand command) {
        log.info("Handling CreateDnsRecordCommand for record ID: {}", command.recordId());
        Objects.requireNonNull(command.workspaceId(), "Workspace ID required");
        Objects.requireNonNull(command.clusterId(), "Cluster ID required");
        Objects.requireNonNull(command.hostname(), "Hostname required");
        Objects.requireNonNull(command.targetValue(), "Target value required");

        UUID rId = command.recordId() != null ? command.recordId() : UUID.randomUUID();

        DnsRecordCreatedEvent event = DnsRecordCreatedEvent.builder()
                .recordId(rId)
                .workspaceId(command.workspaceId())
                .clusterId(command.clusterId())
                .hostname(command.hostname())
                .recordType(command.recordType() != null ? command.recordType() : DnsRecordType.A)
                .targetValue(command.targetValue())
                .ttl(command.ttl() > 0 ? command.ttl() : 300)
                .proxied(command.proxied())
                .createdAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(DeleteDnsRecordCommand command) {
        log.info("Handling DeleteDnsRecordCommand for record ID: {}", command.recordId());

        DnsRecordDeletedEvent event = DnsRecordDeletedEvent.builder()
                .recordId(this.id)
                .deletedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(DnsRecordCreatedEvent event) {
        this.id = event.recordId();
        this.workspaceId = event.workspaceId();
        this.clusterId = event.clusterId();
        this.hostname = event.hostname();
        this.recordType = event.recordType();
        this.targetValue = event.targetValue();
        this.ttl = event.ttl();
        this.proxied = event.proxied();
        this.isDeleted = false;
        this.createdAt = event.createdAt();
        this.updatedAt = event.createdAt();
    }

    @EventSourcingHandler
    public void on(DnsRecordDeletedEvent event) {
        this.isDeleted = true;
        this.updatedAt = event.deletedAt();
    }

    public static DnsRecordAggregate createNew(
            UUID workspaceId, UUID clusterId, String hostname, DnsRecordType type, String target, int ttl, boolean proxied
    ) {
        DnsRecordAggregate r = new DnsRecordAggregate();
        r.setId(UUID.randomUUID());
        r.setWorkspaceId(Objects.requireNonNull(workspaceId, "Workspace ID required"));
        r.setClusterId(Objects.requireNonNull(clusterId, "Cluster ID required"));
        r.setHostname(Objects.requireNonNull(hostname, "Hostname required"));
        r.setRecordType(type != null ? type : DnsRecordType.A);
        r.setTargetValue(Objects.requireNonNull(target, "Target required"));
        r.setTtl(ttl > 0 ? ttl : 300);
        r.setProxied(proxied);
        r.setDeleted(false);
        r.setCreatedAt(Instant.now());
        r.setUpdatedAt(Instant.now());
        return r;
    }
}
