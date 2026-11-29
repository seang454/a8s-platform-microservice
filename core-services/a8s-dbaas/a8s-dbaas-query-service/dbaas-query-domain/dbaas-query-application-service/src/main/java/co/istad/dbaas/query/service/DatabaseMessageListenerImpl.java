package co.istad.dbaas.query.service;

import co.istad.dbaas.domain.aggregate.DatabaseSummaryProjection;
import co.istad.dbaas.domain.event.DatabaseDeployedEvent;
import co.istad.dbaas.domain.event.DatabaseTerminatedEvent;
import co.istad.dbaas.query.service.port.input.DatabaseMessageListener;
import co.istad.dbaas.query.service.port.output.DatabaseSummaryRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class DatabaseMessageListenerImpl implements DatabaseMessageListener {

    private final DatabaseSummaryRepositoryPort repositoryPort;

    @Override
    public void onDatabaseDeployedEvent(DatabaseDeployedEvent event) {
        log.info("Processing DatabaseDeployedEvent for deployment ID: {}", event.deploymentId());
        DatabaseSummaryProjection projection = DatabaseSummaryProjection.builder()
                .id(event.deploymentId())
                .workspaceId(event.workspaceId())
                .name(event.name())
                .engine(event.engine() != null ? event.engine().name() : null)
                .version(event.version())
                .topology(event.topology() != null ? event.topology().name() : null)
                .status(event.status() != null ? event.status().name() : null)
                .build();
        repositoryPort.save(projection);
    }

    @Override
    public void onDatabaseTerminatedEvent(DatabaseTerminatedEvent event) {
        log.info("Processing DatabaseTerminatedEvent for deployment ID: {}", event.deploymentId());
        repositoryPort.findById(event.deploymentId()).ifPresent(projection -> {
            projection.setStatus("TERMINATED");
            repositoryPort.save(projection);
        });
    }
}
