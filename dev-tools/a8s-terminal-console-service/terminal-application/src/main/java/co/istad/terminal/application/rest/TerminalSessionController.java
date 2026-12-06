package co.istad.terminal.application.rest;

import co.istad.a8scommonsecurity.util.TenantSecurityUtils;
import co.istad.terminal.application.dto.StartTerminalSessionRequest;
import co.istad.terminal.application.dto.TerminalSessionResponse;
import co.istad.terminal.domain.aggregate.TerminalSessionAggregate;
import co.istad.terminal.service.port.input.GetTerminalSessionUseCase;
import co.istad.terminal.service.port.input.StartTerminalSessionUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/terminals")
@RequiredArgsConstructor
public class TerminalSessionController {

    private final StartTerminalSessionUseCase startTerminalSessionUseCase;
    private final GetTerminalSessionUseCase getTerminalSessionUseCase;

    @PostMapping
    public ResponseEntity<TerminalSessionResponse> startSession(
            @Valid @RequestBody StartTerminalSessionRequest request,
            Authentication authentication
    ) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        UUID ownerUserUuid = (!TenantSecurityUtils.isAdmin(authentication) && callerUserId != null)
                ? callerUserId
                : request.userUuid();
        StartTerminalSessionUseCase.StartTerminalSessionCommand cmd = new StartTerminalSessionUseCase.StartTerminalSessionCommand(
                ownerUserUuid,
                request.clusterId(),
                request.namespace(),
                request.podName(),
                request.containerName()
        );
        TerminalSessionAggregate session = startTerminalSessionUseCase.startSession(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(TerminalSessionResponse.fromDomain(session));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TerminalSessionResponse> getSession(@PathVariable UUID id, Authentication authentication) {
        return getTerminalSessionUseCase.getSessionById(id)
                .map(session -> {
                    if (!TenantSecurityUtils.canAccessOwner(session.getUserUuid(), authentication)) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<TerminalSessionResponse>build();
                    }
                    return ResponseEntity.ok(TerminalSessionResponse.fromDomain(session));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{userUuid}")
    public ResponseEntity<List<TerminalSessionResponse>> getByUserUuid(
            @PathVariable UUID userUuid,
            Authentication authentication
    ) {
        if (!TenantSecurityUtils.canAccessOwner(userUuid, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<TerminalSessionResponse> list = getTerminalSessionUseCase.getSessionsByUserUuid(userUuid)
                .stream()
                .map(TerminalSessionResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
