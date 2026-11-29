package co.istad.ai.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record StartAiConversationCommand(
        @TargetAggregateIdentifier
        UUID conversationId,
        UUID userUuid,
        UUID workspaceId,
        String title,
        String modelName
) {}
