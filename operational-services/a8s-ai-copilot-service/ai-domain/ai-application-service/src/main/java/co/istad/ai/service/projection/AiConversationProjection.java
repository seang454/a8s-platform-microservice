package co.istad.ai.service.projection;

import co.istad.ai.domain.aggregate.AiConversationAggregate;
import co.istad.ai.domain.event.AiConversationStartedEvent;
import co.istad.ai.domain.event.AiConversationTitleUpdatedEvent;
import co.istad.ai.service.port.output.AiConversationRepositoryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class AiConversationProjection {

    private final AiConversationRepositoryPort repositoryPort;

    @EventHandler
    public void on(AiConversationStartedEvent event) {
        log.info("Projecting AiConversationStartedEvent for conversationId={}", event.conversationId());
        AiConversationAggregate doc = AiConversationAggregate.builder()
                .id(event.conversationId())
                .userUuid(event.userUuid())
                .workspaceId(event.workspaceId())
                .title(event.title())
                .modelName(event.modelName())
                .createdAt(event.createdAt())
                .updatedAt(event.createdAt())
                .build();
        repositoryPort.save(doc);
    }

    @EventHandler
    public void on(AiConversationTitleUpdatedEvent event) {
        log.info("Projecting AiConversationTitleUpdatedEvent for conversationId={}", event.conversationId());
        repositoryPort.findById(event.conversationId()).ifPresent(conv -> {
            conv.setTitle(event.title());
            conv.setUpdatedAt(event.updatedAt());
            repositoryPort.save(conv);
        });
    }
}
