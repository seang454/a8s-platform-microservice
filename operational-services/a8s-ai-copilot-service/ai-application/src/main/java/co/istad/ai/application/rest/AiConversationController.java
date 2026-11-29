package co.istad.ai.application.rest;

import co.istad.ai.application.dto.AiConversationResponse;
import co.istad.ai.application.dto.StartAiConversationRequest;
import co.istad.ai.domain.aggregate.AiConversationAggregate;
import co.istad.ai.service.port.input.GetAiConversationUseCase;
import co.istad.ai.service.port.input.StartAiConversationUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ai-conversations")
@RequiredArgsConstructor
public class AiConversationController {

    private final StartAiConversationUseCase startAiConversationUseCase;
    private final GetAiConversationUseCase getAiConversationUseCase;

    @PostMapping
    public ResponseEntity<AiConversationResponse> startConversation(@Valid @RequestBody StartAiConversationRequest request) {
        StartAiConversationUseCase.StartConversationCommand cmd = new StartAiConversationUseCase.StartConversationCommand(
                request.userUuid(),
                request.workspaceId(),
                request.title()
        );
        AiConversationAggregate started = startAiConversationUseCase.startConversation(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(AiConversationResponse.fromDomain(started));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AiConversationResponse> getConversation(@PathVariable UUID id) {
        return getAiConversationUseCase.getConversationById(id)
                .map(AiConversationResponse::fromDomain)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{userUuid}")
    public ResponseEntity<List<AiConversationResponse>> getByUserUuid(@PathVariable UUID userUuid) {
        List<AiConversationResponse> list = getAiConversationUseCase.getConversationsByUserUuid(userUuid)
                .stream()
                .map(AiConversationResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
