package co.istad.dbaas.application.rest;

import co.istad.dbaas.application.dto.DatabaseSummaryResponse;
import co.istad.dbaas.query.service.port.input.GetDatabaseSummaryUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping({"/api/v1/database-summaries", "/api/v1/databases", "/api/v1/database-deployments"})
@RequiredArgsConstructor
public class DatabaseQueryController {

    private final GetDatabaseSummaryUseCase getDatabaseSummaryUseCase;

    @GetMapping("/{id}")
    public ResponseEntity<DatabaseSummaryResponse> getSummaryById(@PathVariable UUID id) {
        return getDatabaseSummaryUseCase.getSummaryById(id)
                .map(DatabaseSummaryResponse::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<DatabaseSummaryResponse>> getSummariesByWorkspace(@PathVariable UUID workspaceId) {
        List<DatabaseSummaryResponse> responses = getDatabaseSummaryUseCase.getSummariesByWorkspaceId(workspaceId)
                .stream()
                .map(DatabaseSummaryResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }
}
