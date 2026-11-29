package co.istad.ai.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record AiConversationStartedEvent(
        UUID conversationId,
        UUID userUuid,
        UUID workspaceId,
        String title,
        String modelName,
        Instant createdAt
) {}
