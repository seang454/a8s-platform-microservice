package co.istad.security.application.rest;

import co.istad.security.application.dto.SecurityScanJobResponse;
import co.istad.security.application.dto.TriggerSecurityScanRequest;
import co.istad.security.domain.aggregate.SecurityScanJobAggregate;
import co.istad.security.service.port.input.GetSecurityScanUseCase;
import co.istad.security.service.port.input.TriggerSecurityScanUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping({"/api/v1/security-scans", "/api/v1/image-scanner"})
@RequiredArgsConstructor
public class SecurityScanController {

    private final TriggerSecurityScanUseCase triggerSecurityScanUseCase;
    private final GetSecurityScanUseCase getSecurityScanUseCase;

    @PostMapping
    public ResponseEntity<SecurityScanJobResponse> triggerScan(@Valid @RequestBody TriggerSecurityScanRequest request) {
        TriggerSecurityScanUseCase.TriggerScanCommand cmd = new TriggerSecurityScanUseCase.TriggerScanCommand(
                request.projectId(),
                request.containerImage(),
                request.scannerType()
        );
        SecurityScanJobAggregate job = triggerSecurityScanUseCase.triggerScan(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(SecurityScanJobResponse.fromDomain(job));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SecurityScanJobResponse> getScan(@PathVariable UUID id) {
        return getSecurityScanUseCase.getScanById(id)
                .map(SecurityScanJobResponse::fromDomain)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/project/{projectId}")
    public ResponseEntity<List<SecurityScanJobResponse>> getByProjectId(@PathVariable UUID projectId) {
        List<SecurityScanJobResponse> list = getSecurityScanUseCase.getScansByProjectId(projectId)
                .stream()
                .map(SecurityScanJobResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
