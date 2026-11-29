package co.istad.dbaas.application.rest;

import co.istad.dbaas.application.dto.DatabaseDeploymentResponse;
import co.istad.dbaas.application.dto.DeployDatabaseRequest;
import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;
import co.istad.dbaas.service.port.input.DeployDatabaseUseCase;
import co.istad.dbaas.service.port.input.GetDatabaseDeploymentUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping({"/api/v1/databases", "/api/v1/database-deployments"})
@RequiredArgsConstructor
public class DatabaseDeploymentController {

    private final DeployDatabaseUseCase deployDatabaseUseCase;
    private final GetDatabaseDeploymentUseCase getDatabaseDeploymentUseCase;

    @PostMapping
    public ResponseEntity<DatabaseDeploymentResponse> deployDatabase(@Valid @RequestBody DeployDatabaseRequest request) {
        DeployDatabaseUseCase.DeployDatabaseCommand command = new DeployDatabaseUseCase.DeployDatabaseCommand(
                request.workspaceId(),
                request.name(),
                request.engine(),
                request.version(),
                request.topology(),
                request.profile(),
                request.storageSize()
        );
        DatabaseDeploymentAggregate aggregate = deployDatabaseUseCase.deployDatabase(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(DatabaseDeploymentResponse.from(aggregate));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DatabaseDeploymentResponse> getDatabaseById(@PathVariable UUID id) {
        return getDatabaseDeploymentUseCase.getDatabaseById(id)
                .map(DatabaseDeploymentResponse::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<DatabaseDeploymentResponse>> getDatabasesByWorkspace(@PathVariable UUID workspaceId) {
        List<DatabaseDeploymentResponse> responses = getDatabaseDeploymentUseCase.getDatabasesByWorkspaceId(workspaceId)
                .stream()
                .map(DatabaseDeploymentResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }
}
