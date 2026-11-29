package co.istad.ai.service.port.input;

import co.istad.ai.domain.aggregate.AiConversationAggregate;

import java.util.UUID;

public interface StartAiConversationUseCase {
    AiConversationAggregate startConversation(StartConversationCommand command);

    record StartConversationCommand(
            UUID userUuid,
            UUID workspaceId,
            String title
    ) {}
}
