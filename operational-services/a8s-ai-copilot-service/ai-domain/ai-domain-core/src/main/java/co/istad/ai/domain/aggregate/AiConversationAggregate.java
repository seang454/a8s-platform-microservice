package co.istad.ai.domain.aggregate;

import co.istad.a8scommoncore.domain.AggregateRoot;
import co.istad.ai.domain.command.StartAiConversationCommand;
import co.istad.ai.domain.command.UpdateAiConversationTitleCommand;
import co.istad.ai.domain.event.AiConversationStartedEvent;
import co.istad.ai.domain.event.AiConversationTitleUpdatedEvent;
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
public class AiConversationAggregate extends AggregateRoot<UUID> {

    @AggregateIdentifier
    private UUID id;

    private UUID userUuid;
    private UUID workspaceId;
    private String title;
    private String modelName;
    private Instant createdAt;
    private Instant updatedAt;

    @CommandHandler
    public AiConversationAggregate(StartAiConversationCommand command) {
        log.info("Handling StartAiConversationCommand for conversation ID: {}", command.conversationId());
        Objects.requireNonNull(command.userUuid(), "User UUID required");

        UUID cId = command.conversationId() != null ? command.conversationId() : UUID.randomUUID();

        AiConversationStartedEvent event = AiConversationStartedEvent.builder()
                .conversationId(cId)
                .userUuid(command.userUuid())
                .workspaceId(command.workspaceId())
                .title(command.title() != null ? command.title() : "New Diagnosis Session")
                .modelName(command.modelName() != null ? command.modelName() : "gemini-2.5-flash")
                .createdAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @CommandHandler
    public void handle(UpdateAiConversationTitleCommand command) {
        log.info("Handling UpdateAiConversationTitleCommand for conversation ID: {}", command.conversationId());
        Objects.requireNonNull(command.newTitle(), "Title required");

        AiConversationTitleUpdatedEvent event = AiConversationTitleUpdatedEvent.builder()
                .conversationId(this.id)
                .title(command.newTitle())
                .updatedAt(Instant.now())
                .build();

        AggregateLifecycle.apply(event);
    }

    @EventSourcingHandler
    public void on(AiConversationStartedEvent event) {
        this.id = event.conversationId();
        this.userUuid = event.userUuid();
        this.workspaceId = event.workspaceId();
        this.title = event.title();
        this.modelName = event.modelName();
        this.createdAt = event.createdAt();
        this.updatedAt = event.createdAt();
    }

    @EventSourcingHandler
    public void on(AiConversationTitleUpdatedEvent event) {
        this.title = event.title();
        this.updatedAt = event.updatedAt();
    }

    public static AiConversationAggregate startNew(UUID userUuid, UUID workspaceId, String title) {
        AiConversationAggregate c = new AiConversationAggregate();
        c.setId(UUID.randomUUID());
        c.setUserUuid(Objects.requireNonNull(userUuid, "User UUID required"));
        c.setWorkspaceId(workspaceId);
        c.setTitle(title != null ? title : "New Diagnosis Session");
        c.setModelName("gemini-2.5-flash");
        c.setCreatedAt(Instant.now());
        c.setUpdatedAt(Instant.now());
        return c;
    }
}
