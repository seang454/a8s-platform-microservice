package co.istad.dbaas.application.listener;

import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;
import co.istad.dbaas.domain.enums.DatabaseStatus;
import co.istad.dbaas.domain.event.DatabaseDeployedEvent;
import co.istad.dbaas.domain.event.DatabaseTerminatedEvent;
import co.istad.dbaas.service.port.output.DatabaseDeploymentRepositoryPort;
import co.istad.dbaas.service.port.output.DatabaseEventPublisherPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("dbaas-group")
public class DatabaseDeploymentProjection {

    private final DatabaseDeploymentRepositoryPort repositoryPort;
    private final DatabaseEventPublisherPort eventPublisherPort;

    @EventHandler
    public void on(DatabaseDeployedEvent event) {
        log.info("Projection handling DatabaseDeployedEvent for database ID: {}", event.deploymentId());

        DatabaseDeploymentAggregate aggregate = DatabaseDeploymentAggregate.builder()
                .id(event.deploymentId())
                .workspaceId(event.workspaceId())
                .name(event.name())
                .engine(event.engine())
                .engineVersion(event.version())
                .topology(event.topology())
                .profile(event.profile())
                .storageSize(event.storageSize())
                .status(event.status())
                .build();

        DatabaseDeploymentAggregate saved = repositoryPort.save(aggregate);

        if (eventPublisherPort != null) {
            eventPublisherPort.publishDatabaseDeployed(saved);
        }
    }

    @EventHandler
    public void on(DatabaseTerminatedEvent event) {
        log.info("Projection handling DatabaseTerminatedEvent for database ID: {}", event.deploymentId());

        repositoryPort.findById(event.deploymentId()).ifPresent(db -> {
            db.setStatus(DatabaseStatus.TERMINATED);
            repositoryPort.save(db);
        });
    }
}
