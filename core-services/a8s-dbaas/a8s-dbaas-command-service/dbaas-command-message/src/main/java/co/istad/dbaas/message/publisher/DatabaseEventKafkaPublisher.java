package co.istad.dbaas.message.publisher;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;
import co.istad.dbaas.service.port.output.DatabaseEventPublisherPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DatabaseEventKafkaPublisher implements DatabaseEventPublisherPort {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public void publishDatabaseDeployed(DatabaseDeploymentAggregate deployment) {
        A8sEvent<DatabaseDeploymentAggregate> event = new A8sEvent<>("DATABASE_DEPLOYED", deployment.getId(), deployment);
        log.info("Publishing DATABASE_DEPLOYED event for database ID: {}", deployment.getId());
        kafkaTemplate.send(A8sKafkaTopics.DBAAS_EVENTS, deployment.getId().toString(), event);
    }

    @Override
    public void publishDatabaseTerminated(DatabaseDeploymentAggregate deployment) {
        A8sEvent<DatabaseDeploymentAggregate> event = new A8sEvent<>("DATABASE_TERMINATED", deployment.getId(), deployment);
        log.info("Publishing DATABASE_TERMINATED event for database ID: {}", deployment.getId());
        kafkaTemplate.send(A8sKafkaTopics.DBAAS_EVENTS, deployment.getId().toString(), event);
    }
}
