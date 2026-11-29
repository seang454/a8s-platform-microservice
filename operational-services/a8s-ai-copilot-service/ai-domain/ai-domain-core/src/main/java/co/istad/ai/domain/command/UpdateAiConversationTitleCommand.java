package co.istad.ai.domain.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.util.UUID;

public record UpdateAiConversationTitleCommand(
        @TargetAggregateIdentifier
        UUID conversationId,
        String newTitle
) {}
