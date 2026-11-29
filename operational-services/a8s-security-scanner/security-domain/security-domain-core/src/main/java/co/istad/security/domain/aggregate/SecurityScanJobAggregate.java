package co.istad.security.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.security.domain.command.CompleteSecurityScanCommand;
import co.istad.security.domain.command.InitiateSecurityScanCommand;
import co.istad.security.domain.enums.ScanStatus;
import co.istad.security.domain.enums.ScannerType;
import co.istad.security.domain.event.SecurityScanCompletedEvent;
import co.istad.security.domain.event.SecurityScanInitiatedEvent;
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
public class SecurityScanJobAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID projectId;
    private String containerImage;
    private ScannerType scannerType;
    private ScanStatus status;
    private int criticalVulnerabilities;
    private int highVulnerabilities;
    private int mediumVulnerabilities;
    private int lowVulnerabilities;
    private Instant startedAt;
    private Instant finishedAt;

    @CommandHandler
    public SecurityScanJobAggregate(InitiateSecurityScanCommand command) {
        log.info("Handling InitiateSecurityScanCommand for scan job ID: {}", command.scanJobId());
        Objects.requireNonNull(command.projectId(), "Project ID required");
        Objects.requireNonNull(command.containerImage(), "Container image required");

        UUID jId = command.scanJobId() != null ? command.scanJobId() : UUID.randomUUID();

        SecurityScanInitiatedEvent event = SecurityScanInitiatedEvent.builder()
                .scanJobId(jId)
                .projectId(command.projectId())
                .containerImage(command.containerImage())
                .scannerType(command.scannerType() != null ? command.scannerType() : ScannerType.TRIVY)
                .status(ScanStatus.QUEUED)
                .startedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(CompleteSecurityScanCommand command) {
        log.info("Handling CompleteSecurityScanCommand for scan job ID: {}", command.scanJobId());

        ScanStatus s = command.criticalVulnerabilities() > 0 ? ScanStatus.FAILED : ScanStatus.PASSED;

        SecurityScanCompletedEvent event = SecurityScanCompletedEvent.builder()
                .scanJobId(this.id)
                .criticalVulnerabilities(command.criticalVulnerabilities())
                .highVulnerabilities(command.highVulnerabilities())
                .mediumVulnerabilities(command.mediumVulnerabilities())
                .lowVulnerabilities(command.lowVulnerabilities())
                .status(s)
                .finishedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(SecurityScanInitiatedEvent event) {
        this.id = event.scanJobId();
        this.projectId = event.projectId();
        this.containerImage = event.containerImage();
        this.scannerType = event.scannerType();
        this.status = event.status();
        this.startedAt = event.startedAt();
    }

    @EventSourcingHandler
    public void on(SecurityScanCompletedEvent event) {
        this.criticalVulnerabilities = event.criticalVulnerabilities();
        this.highVulnerabilities = event.highVulnerabilities();
        this.mediumVulnerabilities = event.mediumVulnerabilities();
        this.lowVulnerabilities = event.lowVulnerabilities();
        this.status = event.status();
        this.finishedAt = event.finishedAt();
    }

    public static SecurityScanJobAggregate createNew(UUID projectId, String containerImage, ScannerType type) {
        SecurityScanJobAggregate job = new SecurityScanJobAggregate();
        job.setId(UUID.randomUUID());
        job.setProjectId(Objects.requireNonNull(projectId, "Project ID required"));
        job.setContainerImage(Objects.requireNonNull(containerImage, "Container image required"));
        job.setScannerType(type != null ? type : ScannerType.TRIVY);
        job.setStatus(ScanStatus.QUEUED);
        job.setStartedAt(Instant.now());
        return job;
    }

    public void completeScan(int critical, int high, int medium, int low) {
        this.criticalVulnerabilities = critical;
        this.highVulnerabilities = high;
        this.mediumVulnerabilities = medium;
        this.lowVulnerabilities = low;
        this.status = critical > 0 ? ScanStatus.FAILED : ScanStatus.PASSED;
        this.finishedAt = Instant.now();
    }
}
