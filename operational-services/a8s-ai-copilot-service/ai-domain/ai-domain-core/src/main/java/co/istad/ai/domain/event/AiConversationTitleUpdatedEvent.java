package co.istad.ai.domain.event;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record AiConversationTitleUpdatedEvent(
        UUID conversationId,
        String title,
        Instant updatedAt
) {}
