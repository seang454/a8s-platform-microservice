package co.istad.ai.application.dto;

import co.istad.ai.domain.aggregate.AiConversationAggregate;

import java.time.Instant;
import java.util.UUID;

public record AiConversationResponse(
        UUID id,
        UUID userUuid,
        UUID workspaceId,
        String title,
        String modelName,
        Instant createdAt,
        Instant updatedAt
) {
    public static AiConversationResponse fromDomain(AiConversationAggregate a) {
        return new AiConversationResponse(
                a.getId(),
                a.getUserUuid(),
                a.getWorkspaceId(),
                a.getTitle(),
                a.getModelName(),
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }
}
