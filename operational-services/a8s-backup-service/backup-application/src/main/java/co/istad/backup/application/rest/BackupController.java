package co.istad.backup.application.rest;

import co.istad.backup.application.dto.DatabaseBackupResponse;
import co.istad.backup.application.dto.InitiateBackupRequest;
import co.istad.backup.domain.aggregate.DatabaseBackupAggregate;
import co.istad.backup.service.port.input.GetBackupUseCase;
import co.istad.backup.service.port.input.InitiateBackupUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/backups")
@RequiredArgsConstructor
public class BackupController {

    private final InitiateBackupUseCase initiateBackupUseCase;
    private final GetBackupUseCase getBackupUseCase;

    @PostMapping
    public ResponseEntity<DatabaseBackupResponse> initiateBackup(@Valid @RequestBody InitiateBackupRequest request) {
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
    public ResponseEntity<DatabaseBackupResponse> getBackup(@PathVariable UUID id) {
        return getBackupUseCase.getBackupById(id)
                .map(DatabaseBackupResponse::fromDomain)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/database/{databaseId}")
    public ResponseEntity<List<DatabaseBackupResponse>> getByDatabaseId(@PathVariable UUID databaseId) {
        List<DatabaseBackupResponse> list = getBackupUseCase.getBackupsByDatabaseId(databaseId)
                .stream()
                .map(DatabaseBackupResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
