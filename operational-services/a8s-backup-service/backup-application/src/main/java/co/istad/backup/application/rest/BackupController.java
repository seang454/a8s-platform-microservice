package co.istad.backup.application.rest;

import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.backup.application.dto.DatabaseBackupResponse;
import co.istad.backup.application.dto.InitiateBackupRequest;
import co.istad.backup.domain.aggregate.DatabaseBackupAggregate;
import co.istad.backup.service.port.input.GetBackupUseCase;
import co.istad.backup.service.port.input.InitiateBackupUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/backups")
@RequiredArgsConstructor
public class BackupController {

    private final InitiateBackupUseCase initiateBackupUseCase;
    private final GetBackupUseCase getBackupUseCase;
    private final WorkspaceOwnershipGuard workspaceOwnershipGuard;

    @PostMapping
    public ResponseEntity<DatabaseBackupResponse> initiateBackup(
            @Valid @RequestBody InitiateBackupRequest request,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(request.workspaceId(), authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        InitiateBackupUseCase.InitiateBackupCommand cmd = new InitiateBackupUseCase.InitiateBackupCommand(
                request.databaseId(),
                request.workspaceId(),
                request.name(),
                request.type()
        );
        DatabaseBackupAggregate initiated = initiateBackupUseCase.initiateBackup(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(DatabaseBackupResponse.fromDomain(initiated));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DatabaseBackupResponse> getBackup(@PathVariable UUID id, Authentication authentication) {
        return getBackupUseCase.getBackupById(id)
                .map(backup -> {
                    if (!workspaceOwnershipGuard.canAccessWorkspace(backup.getWorkspaceId(), authentication)) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<DatabaseBackupResponse>build();
                    }
                    return ResponseEntity.ok(DatabaseBackupResponse.fromDomain(backup));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/database/{databaseId}")
    public ResponseEntity<List<DatabaseBackupResponse>> getByDatabaseId(
            @PathVariable UUID databaseId,
            Authentication authentication
    ) {
        List<DatabaseBackupResponse> list = getBackupUseCase.getBackupsByDatabaseId(databaseId)
                .stream()
                .filter(backup -> workspaceOwnershipGuard.canAccessWorkspace(backup.getWorkspaceId(), authentication))
                .map(DatabaseBackupResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
