package co.istad.ai.application.dto;

import java.time.Instant;
import java.util.UUID;

public record AiDiagnosisResponse(
        UUID conversationId,
        String rootCause,
        String remediationSteps,
        String suggestedYamlFix,
        Instant timestamp
) {}
