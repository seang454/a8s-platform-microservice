package co.istad.dbaas.application.rest;

import co.istad.a8scommonsecurity.util.PlanEntitlementGuard;
import co.istad.dbaas.service.port.input.GitOpsDbClusterUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Handles HA Database Cluster deployments from the A8S frontend by committing
 * per-cluster values.yaml files to db-cluster-gitops for Central Argo CD + argocd-agent.
 */
@RestController
@RequestMapping("/api/v1/cluster/namespaces/{namespace}")
@RequiredArgsConstructor
public class DbClusterGitOpsController {

    private final GitOpsDbClusterUseCase gitOpsDbClusterUseCase;
    private final PlanEntitlementGuard planEntitlementGuard;

    @PostMapping("/cluster-deployments")
    public ResponseEntity<Map<String, Object>> deployClusterDatabase(
            @PathVariable String namespace,
            @RequestBody Map<String, Object> payload,
            Authentication authentication
    ) {
        if (!planEntitlementGuard.hasFeature(authentication, "DATABASE_CLUSTER")) {
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                    "message", "HA Database Cluster deployments require the Premium plan. Upgrade your workspace to continue.",
                    "requiredPlan", "PREMIUM"
            ));
        }
        try {
            Map<String, Object> result = gitOpsDbClusterUseCase.deployClusterDatabase(namespace, payload);
            return ResponseEntity.status(HttpStatus.CREATED).body(result);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("message", ex.getMessage()));
        }
    }

    @GetMapping("/clusters")
    public ResponseEntity<List<Map<String, Object>>> listClusters(@PathVariable String namespace) {
        return ResponseEntity.ok(gitOpsDbClusterUseCase.listClusters(namespace));
    }

    @GetMapping("/cluster-deployments/{clusterId}")
    public ResponseEntity<Map<String, Object>> getClusterDeployment(
            @PathVariable String namespace,
            @PathVariable String clusterId
    ) {
        return gitOpsDbClusterUseCase.getCluster(namespace, clusterId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/cluster-deployments/{clusterId}")
    public ResponseEntity<Map<String, Object>> deleteClusterDeployment(
            @PathVariable String namespace,
            @PathVariable String clusterId,
            @RequestParam(required = false) String targetClusterName
    ) {
        return ResponseEntity.ok(
                gitOpsDbClusterUseCase.deleteClusterDatabase(namespace, clusterId, targetClusterName)
        );
    }
}
