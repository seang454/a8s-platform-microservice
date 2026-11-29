package co.istad.terminal.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.terminal.domain.command.StartTerminalSessionCommand;
import co.istad.terminal.domain.command.TerminateTerminalSessionCommand;
import co.istad.terminal.domain.event.TerminalSessionStartedEvent;
import co.istad.terminal.domain.event.TerminalSessionTerminatedEvent;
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
public class TerminalSessionAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID userUuid;
    private UUID clusterId;
    private String namespace;
    private String podName;
    private String containerName;
    private String status;
    private Instant startedAt;
    private Instant endedAt;

    @CommandHandler
    public TerminalSessionAggregate(StartTerminalSessionCommand command) {
        log.info("Handling StartTerminalSessionCommand for session ID: {}", command.sessionId());
        Objects.requireNonNull(command.userUuid(), "User UUID required");
        Objects.requireNonNull(command.clusterId(), "Cluster ID required");
        Objects.requireNonNull(command.namespace(), "Namespace required");
        Objects.requireNonNull(command.podName(), "Pod required");

        UUID sId = command.sessionId() != null ? command.sessionId() : UUID.randomUUID();

        TerminalSessionStartedEvent event = TerminalSessionStartedEvent.builder()
                .sessionId(sId)
                .userUuid(command.userUuid())
                .clusterId(command.clusterId())
                .namespace(command.namespace())
                .podName(command.podName())
                .containerName(command.containerName() != null ? command.containerName() : "main")
                .status("ACTIVE")
                .startedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(TerminateTerminalSessionCommand command) {
        log.info("Handling TerminateTerminalSessionCommand for session ID: {}", command.sessionId());

        TerminalSessionTerminatedEvent event = TerminalSessionTerminatedEvent.builder()
                .sessionId(this.id)
                .status("TERMINATED")
                .endedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(TerminalSessionStartedEvent event) {
        this.id = event.sessionId();
        this.userUuid = event.userUuid();
        this.clusterId = event.clusterId();
        this.namespace = event.namespace();
        this.podName = event.podName();
        this.containerName = event.containerName();
        this.status = event.status();
        this.startedAt = event.startedAt();
    }

    @EventSourcingHandler
    public void on(TerminalSessionTerminatedEvent event) {
        this.status = event.status();
        this.endedAt = event.endedAt();
    }

    public static TerminalSessionAggregate startSession(
            UUID userUuid, UUID clusterId, String namespace, String pod, String container
    ) {
        TerminalSessionAggregate s = new TerminalSessionAggregate();
        s.setId(UUID.randomUUID());
        s.setUserUuid(Objects.requireNonNull(userUuid, "User UUID required"));
        s.setClusterId(Objects.requireNonNull(clusterId, "Cluster ID required"));
        s.setNamespace(Objects.requireNonNull(namespace, "Namespace required"));
        s.setPodName(Objects.requireNonNull(pod, "Pod required"));
        s.setContainerName(container != null ? container : "main");
        s.setStatus("ACTIVE");
        s.setStartedAt(Instant.now());
        return s;
    }

    public void terminate() {
        this.status = "TERMINATED";
        this.endedAt = Instant.now();
    }
}
