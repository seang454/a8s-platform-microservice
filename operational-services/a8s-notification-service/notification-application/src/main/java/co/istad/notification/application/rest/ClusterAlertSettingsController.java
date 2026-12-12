package co.istad.notification.application.rest;

import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.notification.application.dto.ClusterAlertSettingsRequest;
import co.istad.notification.application.dto.ClusterAlertSettingsResponse;
import co.istad.notification.application.dto.SendTestAlertEmailRequest;
import co.istad.notification.service.ClusterAlertSettingsService;
import co.istad.notification.service.dto.ClusterAlertSettings;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications/cluster-alerts")
@RequiredArgsConstructor
public class ClusterAlertSettingsController {

    private final ClusterAlertSettingsService alertSettingsService;
    private final WorkspaceOwnershipGuard workspaceOwnershipGuard;

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<ClusterAlertSettingsResponse>> getByWorkspace(
            @PathVariable UUID workspaceId,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<ClusterAlertSettingsResponse> list = alertSettingsService.getAllByWorkspaceId(workspaceId).stream()
                .map(s -> ClusterAlertSettingsResponse.fromDomain(s, s.clusterId() != null))
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/workspace/{workspaceId}/cluster/{clusterId}")
    public ResponseEntity<ClusterAlertSettingsResponse> getEffectiveForCluster(
            @PathVariable UUID workspaceId,
            @PathVariable UUID clusterId,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        boolean isOverride = alertSettingsService.findClusterOverride(workspaceId, clusterId).isPresent();
        ClusterAlertSettings effective = alertSettingsService.getEffectiveSettings(workspaceId, clusterId);
        return ResponseEntity.ok(ClusterAlertSettingsResponse.fromDomain(effective, isOverride));
    }

    @PutMapping("/workspace/{workspaceId}")
    public ResponseEntity<ClusterAlertSettingsResponse> saveWorkspaceDefault(
            @PathVariable UUID workspaceId,
            @RequestBody ClusterAlertSettingsRequest request,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        ClusterAlertSettings saved = alertSettingsService.saveWorkspaceDefault(workspaceId, toDomain(workspaceId, null, request));
        return ResponseEntity.ok(ClusterAlertSettingsResponse.fromDomain(saved, false));
    }

    @PutMapping("/workspace/{workspaceId}/cluster/{clusterId}")
    public ResponseEntity<ClusterAlertSettingsResponse> saveClusterOverride(
            @PathVariable UUID workspaceId,
            @PathVariable UUID clusterId,
            @RequestBody ClusterAlertSettingsRequest request,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        ClusterAlertSettings saved = alertSettingsService.saveClusterOverride(workspaceId, clusterId, toDomain(workspaceId, clusterId, request));
        return ResponseEntity.ok(ClusterAlertSettingsResponse.fromDomain(saved, true));
    }

    @DeleteMapping("/workspace/{workspaceId}/cluster/{clusterId}")
    public ResponseEntity<Void> deleteClusterOverride(
            @PathVariable UUID workspaceId,
            @PathVariable UUID clusterId,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        alertSettingsService.deleteClusterOverride(clusterId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/test-email")
    public ResponseEntity<Map<String, Object>> sendTestEmail(@Valid @RequestBody SendTestAlertEmailRequest request) {
        alertSettingsService.sendTestAlertEmail(request.toEmail(), request.clusterName(), request.clusterMode());
        return ResponseEntity.ok(Map.of(
                "sent", true,
                "toEmail", request.toEmail().trim(),
                "message", "Test alert email dispatched to " + request.toEmail().trim()
        ));
    }

    private ClusterAlertSettings toDomain(UUID workspaceId, UUID clusterId, ClusterAlertSettingsRequest r) {
        return new ClusterAlertSettings(
                null,
                workspaceId,
                clusterId,
                r.emailEnabled(),
                r.recipientEmails() != null ? r.recipientEmails() : List.of(),
                r.alertOnDisconnect(),
                r.alertOnNodeUnhealthy(),
                r.alertOnPodCrash(),
                r.alertOnMetricThreshold(),
                r.alertOnLifecycle(),
                r.cooldownMinutes() > 0 ? r.cooldownMinutes() : 15,
                r.sendResolvedEmail(),
                null
        );
    }
}
