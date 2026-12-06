package co.istad.audit.application.rest;

import co.istad.audit.application.dto.AuditLogResponse;
import co.istad.audit.application.dto.RecordAuditLogRequest;
import co.istad.audit.domain.aggregate.AuditLogAggregate;
import co.istad.audit.service.port.input.GetAuditLogUseCase;
import co.istad.audit.service.port.input.RecordAuditLogUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/audit-logs")
@RequiredArgsConstructor
public class AuditLogController {

    private final RecordAuditLogUseCase recordAuditLogUseCase;
    private final GetAuditLogUseCase getAuditLogUseCase;

    @PostMapping
    public ResponseEntity<AuditLogResponse> recordAuditLog(@Valid @RequestBody RecordAuditLogRequest request) {
        RecordAuditLogUseCase.RecordAuditLogCommand cmd = new RecordAuditLogUseCase.RecordAuditLogCommand(
                request.userUuid(),
                request.userEmail(),
                request.workspaceId(),
                request.action(),
                request.resourceType(),
                request.resourceId(),
                request.success(),
                request.detailsJson()
        );
        AuditLogAggregate recorded = recordAuditLogUseCase.recordAuditLog(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(AuditLogResponse.fromDomain(recorded));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AuditLogResponse> getAuditLog(@PathVariable UUID id) {
        return getAuditLogUseCase.getAuditLogById(id)
                .map(AuditLogResponse::fromDomain)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<AuditLogResponse>> getByWorkspaceId(@PathVariable UUID workspaceId) {
        List<AuditLogResponse> list = getAuditLogUseCase.getAuditLogsByWorkspaceId(workspaceId)
                .stream()
                .map(AuditLogResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
