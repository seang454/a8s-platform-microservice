package co.istad.workspace.main.message.listener.axonkafka;

import co.istad.workspace.domain.event.ProjectCreatedEvent;
import co.istad.workspace.domain.event.WorkspaceCreatedEvent;
import co.istad.workspace.domain.event.WorkspaceDeletedEvent;
import co.istad.workspace.domain.port.input.WorkspaceMessageListener;
import co.istad.workspace.main.message.config.AxonKafkaConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
@ProcessingGroup(AxonKafkaConfig.PROCESSOR_NAME)
public class WorkspaceAxonKafkaListener {

    private final WorkspaceMessageListener workspaceMessageListener;

    @EventHandler
    public void on(WorkspaceCreatedEvent event) {
        log.info("on WorkspaceCreatedEvent: {}", event);
        workspaceMessageListener.onWorkspaceCreatedEvent(event);
    }

    @EventHandler
    public void on(ProjectCreatedEvent event) {
        log.info("on ProjectCreatedEvent: {}", event);
        workspaceMessageListener.onProjectCreatedEvent(event);
    }

    @EventHandler
    public void on(WorkspaceDeletedEvent event) {
        log.info("on WorkspaceDeletedEvent: {}", event);
        workspaceMessageListener.onWorkspaceDeletedEvent(event);
    }
}
