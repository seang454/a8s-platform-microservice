package co.istad.dbaas.application.rest;

import co.istad.a8scommonsecurity.util.PlanEntitlementGuard;
import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.dbaas.application.dto.DatabaseDeploymentResponse;
import co.istad.dbaas.application.dto.DeployDatabaseRequest;
import co.istad.dbaas.domain.aggregate.DatabaseDeploymentAggregate;
import co.istad.dbaas.service.port.input.DeployDatabaseUseCase;
import co.istad.dbaas.service.port.input.GetDatabaseDeploymentUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping({"/api/v1/databases", "/api/v1/database-deployments"})
@RequiredArgsConstructor
public class DatabaseDeploymentController {

    private final DeployDatabaseUseCase deployDatabaseUseCase;
    private final GetDatabaseDeploymentUseCase getDatabaseDeploymentUseCase;
    private final WorkspaceOwnershipGuard workspaceOwnershipGuard;
    private final PlanEntitlementGuard planEntitlementGuard;

    @PostMapping
    public ResponseEntity<?> deployDatabase(
            @Valid @RequestBody DeployDatabaseRequest request,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(request.workspaceId(), authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        String topology = request.topology() != null ? request.topology().toString().toUpperCase() : "SINGLE";
        boolean isCluster = topology.contains("CLUSTER") || topology.contains("HA") || topology.contains("REPLICA");
        if (isCluster) {
            if (!planEntitlementGuard.hasFeature(authentication, "DATABASE_CLUSTER")) {
                return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                        "message", "HA Database Cluster deployments require the Premium plan. Upgrade your workspace to continue.",
                        "requiredPlan", "PREMIUM"
                ));
            }
        } else if (!planEntitlementGuard.hasFeature(authentication, "SINGLE_DATABASE_BASIC")) {
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                    "message", "Database deployments require the Education, Plus, Pro, or Premium plan. Free plan supports Monolithic deployments only.",
                    "requiredPlan", "EDUCATION"
            ));
        }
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
    public ResponseEntity<DatabaseDeploymentResponse> getDatabaseById(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        return getDatabaseDeploymentUseCase.getDatabaseById(id)
                .map(db -> {
                    if (!workspaceOwnershipGuard.canAccessWorkspace(db.getWorkspaceId(), authentication)) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<DatabaseDeploymentResponse>build();
                    }
                    return ResponseEntity.ok(DatabaseDeploymentResponse.from(db));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<DatabaseDeploymentResponse>> getDatabasesByWorkspace(
            @PathVariable UUID workspaceId,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<DatabaseDeploymentResponse> responses = getDatabaseDeploymentUseCase.getDatabasesByWorkspaceId(workspaceId)
                .stream()
                .map(DatabaseDeploymentResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }
}
