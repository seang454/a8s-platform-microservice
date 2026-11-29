package co.istad.ai.service.port.input;

import co.istad.ai.domain.aggregate.AiConversationAggregate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GetAiConversationUseCase {
    Optional<AiConversationAggregate> getConversationById(UUID id);
    List<AiConversationAggregate> getConversationsByUserUuid(UUID userUuid);
    List<AiConversationAggregate> getConversationsByWorkspaceId(UUID workspaceId);
}
