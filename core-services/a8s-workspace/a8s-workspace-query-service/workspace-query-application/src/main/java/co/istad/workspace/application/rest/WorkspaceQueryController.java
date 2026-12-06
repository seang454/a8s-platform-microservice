package co.istad.workspace.application.rest;

import co.istad.a8scommonsecurity.util.TenantSecurityUtils;
import co.istad.workspace.application.dto.WorkspaceSummaryResponse;
import co.istad.workspace.domain.port.input.GetWorkspaceSummaryUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/workspace-summaries")
@RequiredArgsConstructor
public class WorkspaceQueryController {

    private final GetWorkspaceSummaryUseCase getWorkspaceSummaryUseCase;

    @GetMapping("/{id}")
    public ResponseEntity<WorkspaceSummaryResponse> getSummaryById(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        return getWorkspaceSummaryUseCase.getSummaryById(id)
                .map(summary -> {
                    if (!TenantSecurityUtils.canAccessOwner(summary.getUserUuid(), authentication)) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<WorkspaceSummaryResponse>build();
                    }
                    return ResponseEntity.ok(WorkspaceSummaryResponse.from(summary));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{userUuid}")
    public ResponseEntity<List<WorkspaceSummaryResponse>> getSummariesByUser(
            @PathVariable UUID userUuid,
            Authentication authentication
    ) {
        if (!TenantSecurityUtils.canAccessOwner(userUuid, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<WorkspaceSummaryResponse> responses = getWorkspaceSummaryUseCase.getSummariesByUserUuid(userUuid)
                .stream()
                .map(WorkspaceSummaryResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }
}
