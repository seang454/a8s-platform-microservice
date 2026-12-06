package co.istad.security.application.rest;

import co.istad.a8scommonsecurity.util.PlanEntitlementGuard;
import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.security.application.dto.SecurityScanJobResponse;
import co.istad.security.application.dto.TriggerSecurityScanRequest;
import co.istad.security.domain.aggregate.SecurityScanJobAggregate;
import co.istad.security.service.port.input.GetSecurityScanUseCase;
import co.istad.security.service.port.input.TriggerSecurityScanUseCase;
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
@RequestMapping({"/api/v1/security-scans", "/api/v1/image-scanner"})
@RequiredArgsConstructor
public class SecurityScanController {

    private final TriggerSecurityScanUseCase triggerSecurityScanUseCase;
    private final GetSecurityScanUseCase getSecurityScanUseCase;
    private final WorkspaceOwnershipGuard workspaceOwnershipGuard;
    private final PlanEntitlementGuard planEntitlementGuard;

    @PostMapping
    public ResponseEntity<?> triggerScan(
            @Valid @RequestBody TriggerSecurityScanRequest request,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessProject(request.projectId(), authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        int maxScans = planEntitlementGuard.getLimit(authentication, "securityScansPerMonth", 5);
        if (maxScans > 0) {
            int existingScans = getSecurityScanUseCase.getScansByProjectId(request.projectId()).size();
            if (existingScans >= maxScans) {
                return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                        "message", "Security scan limit reached for the Free plan (" + maxScans + " scans/month). Upgrade for unlimited auto-scans.",
                        "securityScansPerMonth", maxScans
                ));
            }
        }
        TriggerSecurityScanUseCase.TriggerScanCommand cmd = new TriggerSecurityScanUseCase.TriggerScanCommand(
                request.projectId(),
                request.containerImage(),
                request.scannerType()
        );
        SecurityScanJobAggregate job = triggerSecurityScanUseCase.triggerScan(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(SecurityScanJobResponse.fromDomain(job));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SecurityScanJobResponse> getScan(@PathVariable UUID id, Authentication authentication) {
        return getSecurityScanUseCase.getScanById(id)
                .map(scan -> {
                    if (!workspaceOwnershipGuard.canAccessProject(scan.getProjectId(), authentication)) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<SecurityScanJobResponse>build();
                    }
                    return ResponseEntity.ok(SecurityScanJobResponse.fromDomain(scan));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/project/{projectId}")
    public ResponseEntity<List<SecurityScanJobResponse>> getByProjectId(
            @PathVariable UUID projectId,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessProject(projectId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<SecurityScanJobResponse> list = getSecurityScanUseCase.getScansByProjectId(projectId)
                .stream()
                .map(SecurityScanJobResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
