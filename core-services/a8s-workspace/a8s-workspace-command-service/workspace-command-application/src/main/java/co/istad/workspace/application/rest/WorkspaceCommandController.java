package co.istad.workspace.application.rest;

import co.istad.workspace.application.dto.CreateWorkspaceRequest;
import co.istad.workspace.application.dto.WorkspaceResponse;
import co.istad.workspace.domain.aggregate.WorkspaceAggregate;
import co.istad.workspace.service.port.input.CreateWorkspaceUseCase;
import co.istad.workspace.service.port.input.GetWorkspaceUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/workspaces")
@RequiredArgsConstructor
public class WorkspaceCommandController {

    private final CreateWorkspaceUseCase createWorkspaceUseCase;
    private final GetWorkspaceUseCase getWorkspaceUseCase;

    @PostMapping
    public ResponseEntity<WorkspaceResponse> createWorkspace(@Valid @RequestBody CreateWorkspaceRequest request) {
        CreateWorkspaceUseCase.CreateWorkspaceCommand command = new CreateWorkspaceUseCase.CreateWorkspaceCommand(
                request.userUuid(),
                request.name(),
                request.namespace(),
                request.planTier()
        );
        WorkspaceAggregate workspace = createWorkspaceUseCase.createWorkspace(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(WorkspaceResponse.from(workspace));
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkspaceResponse> getWorkspaceById(@PathVariable UUID id) {
        return getWorkspaceUseCase.getWorkspaceById(id)
                .map(WorkspaceResponse::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{userUuid}")
    public ResponseEntity<List<WorkspaceResponse>> getWorkspacesByUserUuid(@PathVariable UUID userUuid) {
        List<WorkspaceResponse> responses = getWorkspaceUseCase.getWorkspacesByUserUuid(userUuid)
                .stream()
                .map(WorkspaceResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/bootstrap")
    public ResponseEntity<Map<String, Object>> getWorkspaceBootstrapStatus() {
        return ResponseEntity.ok(Map.of(
                "onboarded", true,
                "emailVerified", true,
                "namespace", "default-ns",
                "workspaceId", UUID.randomUUID().toString(),
                "grafanaUsername", "admin",
                "status", "READY"
        ));
    }

    @PostMapping("/bootstrap")
    public ResponseEntity<Map<String, Object>> triggerWorkspaceBootstrap(@RequestBody(required = false) Map<String, Object> body) {
        return ResponseEntity.ok(Map.of(
                "onboarded", true,
                "emailVerified", true,
                "namespace", "user-workspace-ns",
                "workspaceId", UUID.randomUUID().toString(),
                "status", "READY"
        ));
    }

    @GetMapping("/quota-pricing")
    public ResponseEntity<Map<String, Object>> getQuotaPricing() {
        return ResponseEntity.ok(Map.of(
                "cpuPerCore", 10.0,
                "ramPerGi", 5.0,
                "storagePerGi", 0.5,
                "plusPlan", 21.0,
                "proPlan", 29.0,
                "premiumBase", 29.0,
                "premiumIncludedStorageGi", 100.0,
                "premiumExtraStoragePerGb", 0.5,
                "testMode", false,
                "testPrice", 1.0
        ));
    }

    @PostMapping("/quota-requests")
    public ResponseEntity<Map<String, Object>> submitQuotaRequest(@RequestBody(required = false) Map<String, Object> request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", UUID.randomUUID().toString(),
                "status", "PENDING",
                "amount", 21.0,
                "currency", "USD"
        ));
    }

    @GetMapping("/quota-requests/payment-status")
    public ResponseEntity<Map<String, Object>> getQuotaPaymentStatus() {
        return ResponseEntity.ok(Map.of("status", "PAID"));
    }

    @GetMapping("/{workspaceId}/provisioning-status")
    public ResponseEntity<Map<String, Object>> getProvisioningStatus(@PathVariable UUID workspaceId) {
        return ResponseEntity.ok(Map.of(
                "workspaceId", workspaceId,
                "provisioningStatus", "READY",
                "namespace", "workspace-" + workspaceId.toString().substring(0, 8),
                "error", null
        ));
    }

    @GetMapping("/entitlements")
    public ResponseEntity<Map<String, Object>> getEntitlements() {
        return ResponseEntity.ok(Map.of(
                "planTier", "PRO",
                "maxProjects", 20,
                "maxCpu", 8,
                "maxMemory", "16Gi",
                "maxStorage", "50Gi",
                "customDomainsAllowed", true,
                "backupsAllowed", true
        ));
    }
}
