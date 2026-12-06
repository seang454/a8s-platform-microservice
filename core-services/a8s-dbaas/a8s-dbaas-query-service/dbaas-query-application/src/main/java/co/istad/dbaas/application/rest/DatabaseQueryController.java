package co.istad.dbaas.application.rest;

import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.dbaas.application.dto.DatabaseSummaryResponse;
import co.istad.dbaas.query.service.port.input.GetDatabaseSummaryUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping({"/api/v1/database-summaries", "/api/v1/databases", "/api/v1/database-deployments"})
@RequiredArgsConstructor
public class DatabaseQueryController {

    private final GetDatabaseSummaryUseCase getDatabaseSummaryUseCase;
    private final WorkspaceOwnershipGuard workspaceOwnershipGuard;

    @GetMapping("/{id}")
    public ResponseEntity<DatabaseSummaryResponse> getSummaryById(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        return getDatabaseSummaryUseCase.getSummaryById(id)
                .map(summary -> {
                    if (!workspaceOwnershipGuard.canAccessWorkspace(summary.getWorkspaceId(), authentication)) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<DatabaseSummaryResponse>build();
                    }
                    return ResponseEntity.ok(DatabaseSummaryResponse.from(summary));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<DatabaseSummaryResponse>> getSummariesByWorkspace(
            @PathVariable UUID workspaceId,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<DatabaseSummaryResponse> responses = getDatabaseSummaryUseCase.getSummariesByWorkspaceId(workspaceId)
                .stream()
                .map(DatabaseSummaryResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }
}
