package co.istad.security.service.projection;

import co.istad.security.domain.aggregate.SecurityScanJobAggregate;
import co.istad.security.domain.event.SecurityScanCompletedEvent;
import co.istad.security.domain.event.SecurityScanInitiatedEvent;
import co.istad.security.service.port.output.SecurityScanJobRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class SecurityScanProjection {

    private final SecurityScanJobRepositoryPort repositoryPort;

    @EventHandler
    public void on(SecurityScanInitiatedEvent event) {
        log.info("Projecting SecurityScanInitiatedEvent for scanJobId={}", event.scanJobId());
        SecurityScanJobAggregate doc = SecurityScanJobAggregate.builder()
                .id(event.scanJobId())
                .projectId(event.projectId())
                .containerImage(event.containerImage())
                .scannerType(event.scannerType())
                .status(event.status())
                .startedAt(event.startedAt())
                .build();
        repositoryPort.save(doc);
    }

    @EventHandler
    public void on(SecurityScanCompletedEvent event) {
        log.info("Projecting SecurityScanCompletedEvent for scanJobId={}", event.scanJobId());
        repositoryPort.findById(event.scanJobId()).ifPresent(job -> {
            job.setCriticalVulnerabilities(event.criticalVulnerabilities());
            job.setHighVulnerabilities(event.highVulnerabilities());
            job.setMediumVulnerabilities(event.mediumVulnerabilities());
            job.setLowVulnerabilities(event.lowVulnerabilities());
            job.setStatus(event.status());
            job.setFinishedAt(event.finishedAt());
            repositoryPort.save(job);
        });
    }
}
