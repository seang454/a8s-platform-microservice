package co.istad.provisioner.application.rest;

import co.istad.provisioner.domain.enums.ProvisionedClusterStatus;
import co.istad.provisioner.domain.model.PlacementPlanPreview;
import co.istad.provisioner.domain.model.PlacementPlanRequest;
import co.istad.provisioner.domain.model.ProvisionClusterSpec;
import co.istad.provisioner.domain.model.ProvisionedCluster;
import co.istad.provisioner.domain.model.ProvisioningJob;
import co.istad.provisioner.service.ClusterBillingLifecycleScheduler;
import co.istad.provisioner.service.port.input.ClusterProvisioningUseCase;
import co.istad.provisioner.service.port.input.PlacementPlannerUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provisioner/clusters")
@RequiredArgsConstructor
public class ProvisionedClusterController {

    private final ClusterProvisioningUseCase provisioningUseCase;
    private final PlacementPlannerUseCase placementPlannerUseCase;
    private final ClusterBillingLifecycleScheduler billingLifecycleScheduler;

    @PostMapping("/plan-preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<PlacementPlanPreview> previewPlacementPlan(@RequestBody PlacementPlanRequest request) {
        return ResponseEntity.ok(placementPlannerUseCase.buildPlacementPlan(request));
    }

    @PostMapping("/customer-provision")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProvisionedCluster> customerProvision(
            @RequestBody ProvisionClusterSpec spec,
            Authentication authentication
    ) {
        UUID callerUserId = resolveCallerUserId(authentication);
        ProvisionClusterSpec scopedSpec = callerUserId != null
                ? new ProvisionClusterSpec(
                        spec.clusterId(),
                        spec.orderId(),
                        callerUserId,
                        spec.clusterName(),
                        spec.providerCode(),
                        spec.regionCode(),
                        spec.planCode(),
                        spec.k8sVersion(),
                        spec.nodeCount(),
                        spec.highAvailability(),
                        spec.billingCycle(),
                        spec.sshPublicKey(),
                        spec.agentManifestUrl(),
                        spec.topologyMode(),
                        spec.placements(),
                        spec.clusterEngine(),
                        spec.placementStrategy(),
                        spec.placementPlan(),
                        spec.securityProfile(),
                        spec.securityConfig(),
                        spec.provisionMode(),
                        "CUSTOMER"
                )
                : spec;
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(sanitize(provisioningUseCase.requestProvision(scopedSpec)));
    }

    @GetMapping("/my")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<ProvisionedCluster>> listMyClusters(Authentication authentication) {
        UUID callerUserId = resolveCallerUserId(authentication);
        if (callerUserId == null) {
            return ResponseEntity.ok(List.of());
        }
        return ResponseEntity.ok(provisioningUseCase.listProvisionedClustersByWorkspace(callerUserId)
                .stream()
                .filter(c -> c.getStatus() != ProvisionedClusterStatus.DESTROYED)
                .map(this::sanitize)
                .toList());
    }

    @PostMapping("/{clusterId}/promote")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProvisionedCluster> promoteFreshCluster(
            @PathVariable UUID clusterId,
            @RequestBody(required = false) Map<String, String> body
    ) {
        UUID targetClusterId = null;
        if (body != null && body.get("clusterId") != null && !body.get("clusterId").isBlank()) {
            targetClusterId = UUID.fromString(body.get("clusterId").trim());
        }
        return ResponseEntity.ok(sanitize(provisioningUseCase.promoteFreshClusterToManaged(clusterId, targetClusterId)));
    }

    @GetMapping("/workspace/{workspaceId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<ProvisionedCluster>> listByWorkspace(@PathVariable UUID workspaceId) {
        return ResponseEntity.ok(provisioningUseCase.listProvisionedClustersByWorkspace(workspaceId)
                .stream().map(this::sanitize).toList());
    }

    @DeleteMapping("/customer/{clusterId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProvisionedCluster> customerDestroy(@PathVariable UUID clusterId) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(sanitize(provisioningUseCase.destroyCluster(clusterId)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<ProvisionedCluster>> listAll() {
        return ResponseEntity.ok(provisioningUseCase.listProvisionedClusters().stream().map(this::sanitize).toList());
    }

    @GetMapping("/{clusterId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProvisionedCluster> getOne(@PathVariable UUID clusterId) {
        return provisioningUseCase.getProvisionedCluster(clusterId)
                .map(c -> ResponseEntity.ok(sanitize(c)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{clusterId}/jobs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<ProvisioningJob>> listJobs(@PathVariable UUID clusterId) {
        return ResponseEntity.ok(provisioningUseCase.listJobsForCluster(clusterId));
    }

    @GetMapping("/{clusterId}/ssh-key")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<String> downloadSshKey(
            @PathVariable UUID clusterId,
            Authentication authentication
    ) {
        UUID callerUserId = resolveCallerUserId(authentication);
        boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equalsIgnoreCase(a.getAuthority())
                        || "ROLE_SUPER_ADMIN".equalsIgnoreCase(a.getAuthority()));
        try {
            return provisioningUseCase.getDecryptedSshPrivateKey(clusterId, callerUserId, isAdmin)
                    .map(key -> {
                        String safeName = provisioningUseCase.getProvisionedCluster(clusterId)
                                .map(ProvisionedCluster::getClusterName)
                                .map(n -> n.replaceAll("[^a-zA-Z0-9._-]", "-"))
                                .orElse("cluster-" + clusterId);
                        return ResponseEntity.ok()
                                .header("Content-Disposition", "attachment; filename=\"" + safeName + "-ssh-key.pem\"")
                                .header("Content-Type", "application/x-pem-file; charset=utf-8")
                                .body(key);
                    })
                    .orElse(ResponseEntity.notFound().build());
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ProvisionedCluster> provision(@RequestBody ProvisionClusterSpec spec) {
        String effectiveOwnerType = (spec.ownerType() != null && !spec.ownerType().isBlank())
                ? spec.ownerType().trim().toUpperCase(java.util.Locale.ROOT)
                : "ADMIN";
        ProvisionClusterSpec adminSpec = new ProvisionClusterSpec(
                spec.clusterId(),
                spec.orderId(),
                spec.workspaceId(),
                spec.clusterName(),
                spec.providerCode(),
                spec.regionCode(),
                spec.planCode(),
                spec.k8sVersion(),
                spec.nodeCount(),
                spec.highAvailability(),
                spec.billingCycle(),
                spec.sshPublicKey(),
                spec.agentManifestUrl(),
                spec.topologyMode(),
                spec.placements(),
                spec.clusterEngine(),
                spec.placementStrategy(),
                spec.placementPlan(),
                spec.securityProfile(),
                spec.securityConfig(),
                spec.provisionMode(),
                effectiveOwnerType
        );
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(sanitize(provisioningUseCase.requestProvision(adminSpec)));
    }

    @PatchMapping("/{clusterId}/scale")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ProvisionedCluster> scale(
            @PathVariable UUID clusterId,
            @RequestBody Map<String, Integer> body
    ) {
        int nodeCount = body != null && body.get("nodeCount") != null ? body.get("nodeCount") : 1;
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(sanitize(provisioningUseCase.scaleCluster(clusterId, nodeCount)));
    }

    @DeleteMapping("/{clusterId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ProvisionedCluster> destroy(@PathVariable UUID clusterId) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(sanitize(provisioningUseCase.destroyCluster(clusterId)));
    }

    @PostMapping("/{clusterId}/renew")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProvisionedCluster> renew(@PathVariable UUID clusterId) {
        return ResponseEntity.ok(sanitize(billingLifecycleScheduler.renewCluster(clusterId)));
    }

    @DeleteMapping("/{clusterId}/purge")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> purge(@PathVariable UUID clusterId) {
        provisioningUseCase.purgeClusterRecord(clusterId);
        return ResponseEntity.noContent().build();
    }

    private UUID resolveCallerUserId(Authentication authentication) {
        if (authentication == null) return null;
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            String sub = jwtAuth.getToken().getSubject();
            if (sub != null && !sub.isBlank()) {
                try {
                    return UUID.fromString(sub.trim());
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        String name = authentication.getName();
        if (name != null && !name.isBlank()) {
            try {
                return UUID.fromString(name.trim());
            } catch (IllegalArgumentException ignored) {
            }
        }
        return null;
    }

    /** Never expose encrypted SSH key blobs over REST responses. */
    private ProvisionedCluster sanitize(ProvisionedCluster c) {
        if (c != null) {
            c.setEncryptedSshPrivateKey(null);
        }
        return c;
    }
}
