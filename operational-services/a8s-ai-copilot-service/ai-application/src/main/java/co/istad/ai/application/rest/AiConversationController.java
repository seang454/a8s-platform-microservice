package co.istad.ai.application.rest;

import co.istad.a8scommonsecurity.util.PlanEntitlementGuard;
import co.istad.a8scommonsecurity.util.TenantSecurityUtils;
import co.istad.ai.application.dto.AiConversationResponse;
import co.istad.ai.application.dto.StartAiConversationRequest;
import co.istad.ai.domain.aggregate.AiConversationAggregate;
import co.istad.ai.service.port.input.GetAiConversationUseCase;
import co.istad.ai.service.port.input.StartAiConversationUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ai-conversations")
@RequiredArgsConstructor
public class AiConversationController {

    private final StartAiConversationUseCase startAiConversationUseCase;
    private final GetAiConversationUseCase getAiConversationUseCase;
    private final PlanEntitlementGuard planEntitlementGuard;

    @PostMapping
    public ResponseEntity<?> startConversation(
            @Valid @RequestBody StartAiConversationRequest request,
            Authentication authentication
    ) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        UUID ownerUserUuid = (!TenantSecurityUtils.isAdmin(authentication) && callerUserId != null)
                ? callerUserId
                : request.userUuid();
        int dailyLimit = planEntitlementGuard.getLimit(authentication, "aiCopilotPromptsPerDay", 10);
        if (dailyLimit > 0 && ownerUserUuid != null) {
            Instant since = Instant.now().minus(24, ChronoUnit.HOURS);
            long todayCount = getAiConversationUseCase.getConversationsByUserUuid(ownerUserUuid).stream()
                    .filter(c -> c.getCreatedAt() != null && c.getCreatedAt().isAfter(since))
                    .count();
            if (todayCount >= dailyLimit) {
                return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                        "message", "Daily AI Copilot limit reached for your plan (" + dailyLimit + "/day). Upgrade for higher limits.",
                        "aiCopilotPromptsPerDay", dailyLimit
                ));
            }
        }
        StartAiConversationUseCase.StartConversationCommand cmd = new StartAiConversationUseCase.StartConversationCommand(
                ownerUserUuid,
                request.workspaceId(),
                request.title()
        );
        AiConversationAggregate started = startAiConversationUseCase.startConversation(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(AiConversationResponse.fromDomain(started));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AiConversationResponse> getConversation(@PathVariable UUID id, Authentication authentication) {
        return getAiConversationUseCase.getConversationById(id)
                .map(conv -> {
                    if (!TenantSecurityUtils.canAccessOwner(conv.getUserUuid(), authentication)) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<AiConversationResponse>build();
                    }
                    return ResponseEntity.ok(AiConversationResponse.fromDomain(conv));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{userUuid}")
    public ResponseEntity<List<AiConversationResponse>> getByUserUuid(
            @PathVariable UUID userUuid,
            Authentication authentication
    ) {
        if (!TenantSecurityUtils.canAccessOwner(userUuid, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<AiConversationResponse> list = getAiConversationUseCase.getConversationsByUserUuid(userUuid)
                .stream()
                .map(AiConversationResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
