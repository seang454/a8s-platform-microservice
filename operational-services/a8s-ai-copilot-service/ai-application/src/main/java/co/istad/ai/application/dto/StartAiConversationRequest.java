package co.istad.ai.application.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record StartAiConversationRequest(
        @NotNull(message = "User UUID is required")
        UUID userUuid,
        UUID workspaceId,
        String title
) {}
