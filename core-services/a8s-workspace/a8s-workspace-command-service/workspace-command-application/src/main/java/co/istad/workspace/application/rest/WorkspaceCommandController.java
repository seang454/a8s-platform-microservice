package co.istad.workspace.application.rest;

import co.istad.a8scommonsecurity.util.TenantSecurityUtils;
import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.workspace.application.dto.CreateWorkspaceRequest;
import co.istad.workspace.application.dto.WorkspaceResponse;
import co.istad.workspace.application.service.WorkspaceBillingLifecycleService;
import co.istad.workspace.domain.aggregate.WorkspaceAggregate;
import co.istad.workspace.domain.enums.SubscriptionTier;
import co.istad.workspace.service.port.input.CreateWorkspaceUseCase;
import co.istad.workspace.service.port.input.GetWorkspaceUseCase;
import co.istad.workspace.service.port.output.WorkspaceTeamPort;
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
@RequestMapping("/api/v1/workspaces")
@RequiredArgsConstructor
public class WorkspaceCommandController {

    private final CreateWorkspaceUseCase createWorkspaceUseCase;
    private final GetWorkspaceUseCase getWorkspaceUseCase;
    private final WorkspaceOwnershipGuard workspaceOwnershipGuard;
    private final WorkspaceTeamPort workspaceTeamPort;
    private final WorkspaceBillingLifecycleService billingLifecycleService;

    @PostMapping
    public ResponseEntity<WorkspaceResponse> createWorkspace(
            @Valid @RequestBody CreateWorkspaceRequest request,
            Authentication authentication
    ) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        UUID ownerUserUuid = (!TenantSecurityUtils.isAdmin(authentication) && callerUserId != null)
                ? callerUserId
                : request.userUuid();
        CreateWorkspaceUseCase.CreateWorkspaceCommand command = new CreateWorkspaceUseCase.CreateWorkspaceCommand(
                ownerUserUuid,
                request.name(),
                request.namespace(),
                request.planTier()
        );
        WorkspaceAggregate workspace = createWorkspaceUseCase.createWorkspace(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(WorkspaceResponse.from(workspace));
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkspaceResponse> getWorkspaceById(@PathVariable UUID id, Authentication authentication) {
        return getWorkspaceUseCase.getWorkspaceById(id)
                .map(workspace -> {
                    UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
                    boolean isOwner = TenantSecurityUtils.canAccessOwner(workspace.getUserUuid(), authentication);
                    boolean isMember = callerUserId != null && workspaceTeamPort.findMember(id, callerUserId).isPresent();
                    if (!isOwner && !isMember) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<WorkspaceResponse>build();
                    }
                    return ResponseEntity.ok(WorkspaceResponse.from(workspace));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{userUuid}")
    public ResponseEntity<List<WorkspaceResponse>> getWorkspacesByUserUuid(
            @PathVariable UUID userUuid,
            Authentication authentication
    ) {
        if (!TenantSecurityUtils.canAccessOwner(userUuid, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<WorkspaceResponse> responses = getWorkspaceUseCase.getWorkspacesByUserUuid(userUuid)
                .stream()
                .map(WorkspaceResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/bootstrap")
    public ResponseEntity<Map<String, Object>> getWorkspaceBootstrapStatus(Authentication authentication) {
        return buildBootstrapResponse(authentication);
    }

    @PostMapping("/bootstrap")
    public ResponseEntity<Map<String, Object>> triggerWorkspaceBootstrap(
            @RequestBody(required = false) Map<String, Object> body,
            Authentication authentication
    ) {
        return buildBootstrapResponse(authentication);
    }

    private ResponseEntity<Map<String, Object>> buildBootstrapResponse(Authentication authentication) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Unable to resolve authenticated user UUID from token."));
        }
        String username = TenantSecurityUtils.resolveCallerUsername(authentication);
        String cleanUser = (username != null && !username.isBlank()) ? username.trim() : "user";

        WorkspaceAggregate workspace = getWorkspaceUseCase.getWorkspacesByUserUuid(callerUserId)
                .stream()
                .findFirst()
                .orElseGet(() -> {
                    String slug = cleanUser.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
                    if (slug.isBlank()) slug = "user";
                    if (slug.length() > 24) slug = slug.substring(0, 24);
                    String namespace = "ws-" + slug + "-" + callerUserId.toString().substring(0, 6);
                    String workspaceName = cleanUser + " Workspace";
                    return createWorkspaceUseCase.createWorkspace(new CreateWorkspaceUseCase.CreateWorkspaceCommand(
                            callerUserId,
                            workspaceName,
                            namespace,
                            SubscriptionTier.FREE
                    ));
                });

        Map<String, Object> response = new java.util.LinkedHashMap<>();
        response.put("onboarded", true);
        response.put("emailVerified", true);
        response.put("workspaceId", workspace.getId().toString());
        response.put("name", workspace.getName());
        response.put("namespace", workspace.getNamespace());
        response.put("planTier", workspace.getPlanTier() != null ? workspace.getPlanTier().name() : "FREE");
        response.put("grafanaUsername", cleanUser);
        response.put("status", "READY");
        return ResponseEntity.ok(response);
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
    public ResponseEntity<Map<String, Object>> getProvisioningStatus(
            @PathVariable UUID workspaceId,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(Map.of(
                "workspaceId", workspaceId,
                "provisioningStatus", "READY",
                "namespace", "workspace-" + workspaceId.toString().substring(0, 8),
                "error", null
        ));
    }

    @GetMapping("/entitlements")
    public ResponseEntity<Map<String, Object>> getEntitlements(
            @RequestParam(required = false) UUID workspaceId,
            Authentication authentication
    ) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (workspaceId != null && !workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(billingLifecycleService.buildEntitlements(workspaceId, callerUserId));
    }

    @PostMapping("/{workspaceId}/renew")
    public ResponseEntity<Map<String, Object>> renewWorkspace(
            @PathVariable UUID workspaceId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        String planTier = body != null ? body.get("planTier") : null;
        return ResponseEntity.ok(billingLifecycleService.renewWorkspace(workspaceId, planTier));
    }
}
