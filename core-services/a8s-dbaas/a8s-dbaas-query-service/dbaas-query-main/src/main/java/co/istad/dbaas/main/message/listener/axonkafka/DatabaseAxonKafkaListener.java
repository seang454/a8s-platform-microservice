package co.istad.dbaas.main.message.listener.axonkafka;

import co.istad.dbaas.domain.event.DatabaseDeployedEvent;
import co.istad.dbaas.domain.event.DatabaseTerminatedEvent;
import co.istad.dbaas.main.message.config.AxonKafkaConfig;
import co.istad.dbaas.query.service.port.input.DatabaseMessageListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
@ProcessingGroup(AxonKafkaConfig.PROCESSOR_NAME)
public class DatabaseAxonKafkaListener {

    private final DatabaseMessageListener databaseMessageListener;

    @EventHandler
    public void on(DatabaseDeployedEvent event) {
        log.info("AxonKafka listener received DatabaseDeployedEvent for deployment ID: {}", event.deploymentId());
        databaseMessageListener.onDatabaseDeployedEvent(event);
    }

    @EventHandler
    public void on(DatabaseTerminatedEvent event) {
        log.info("AxonKafka listener received DatabaseTerminatedEvent for deployment ID: {}", event.deploymentId());
        databaseMessageListener.onDatabaseTerminatedEvent(event);
    }
}
