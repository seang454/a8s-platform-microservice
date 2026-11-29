package co.istad.workspace.message.publisher;

import co.istad.a8scommonevents.A8sEvent;
import co.istad.a8scommonevents.A8sKafkaTopics;
import co.istad.workspace.domain.aggregate.WorkspaceAggregate;
import co.istad.workspace.service.port.output.WorkspaceEventPublisherPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class WorkspaceEventKafkaPublisher implements WorkspaceEventPublisherPort {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    public void publishWorkspaceCreated(WorkspaceAggregate workspace) {
        A8sEvent<WorkspaceAggregate> event = new A8sEvent<>("WORKSPACE_CREATED", workspace.getId(), workspace);
        log.info("Publishing WORKSPACE_CREATED event for workspace ID: {}", workspace.getId());
        kafkaTemplate.send(A8sKafkaTopics.WORKSPACE_EVENTS, workspace.getId().toString(), event);
    }

    @Override
    public void publishWorkspaceDeleted(WorkspaceAggregate workspace) {
        A8sEvent<WorkspaceAggregate> event = new A8sEvent<>("WORKSPACE_DELETED", workspace.getId(), workspace);
        log.info("Publishing WORKSPACE_DELETED event for workspace ID: {}", workspace.getId());
        kafkaTemplate.send(A8sKafkaTopics.WORKSPACE_EVENTS, workspace.getId().toString(), event);
    }
}
