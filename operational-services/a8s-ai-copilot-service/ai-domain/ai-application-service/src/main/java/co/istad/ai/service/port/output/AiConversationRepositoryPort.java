package co.istad.ai.service.port.output;

import co.istad.ai.domain.aggregate.AiConversationAggregate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AiConversationRepositoryPort {
    AiConversationAggregate save(AiConversationAggregate aggregate);
    Optional<AiConversationAggregate> findById(UUID id);
    List<AiConversationAggregate> findAllByUserUuid(UUID userUuid);
    List<AiConversationAggregate> findAllByWorkspaceId(UUID workspaceId);
    void deleteById(UUID id);
}
