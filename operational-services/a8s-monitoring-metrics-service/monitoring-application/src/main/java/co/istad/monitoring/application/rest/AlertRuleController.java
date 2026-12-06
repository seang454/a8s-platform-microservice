package co.istad.monitoring.application.rest;

import co.istad.a8scommonsecurity.util.PlanEntitlementGuard;
import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.monitoring.application.dto.AlertRuleResponse;
import co.istad.monitoring.application.dto.CreateAlertRuleRequest;
import co.istad.monitoring.domain.aggregate.AlertRuleAggregate;
import co.istad.monitoring.service.port.input.CreateAlertRuleUseCase;
import co.istad.monitoring.service.port.input.GetAlertRuleUseCase;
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
@RequestMapping({"/api/v1/alert-rules", "/api/v1/alerts"})
@RequiredArgsConstructor
public class AlertRuleController {

    private final CreateAlertRuleUseCase createAlertRuleUseCase;
    private final GetAlertRuleUseCase getAlertRuleUseCase;
    private final WorkspaceOwnershipGuard workspaceOwnershipGuard;
    private final PlanEntitlementGuard planEntitlementGuard;

    @PostMapping
    public ResponseEntity<?> createAlertRule(
            @Valid @RequestBody CreateAlertRuleRequest request,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(request.workspaceId(), authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        int maxAlertRules = planEntitlementGuard.getLimit(authentication, "maxAlertRules", 1);
        if (maxAlertRules > 0) {
            int currentCount = getAlertRuleUseCase.getAlertRulesByWorkspaceId(request.workspaceId()).size();
            if (currentCount >= maxAlertRules) {
                return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                        "message", "Alert rule limit reached for your plan (" + maxAlertRules + " alert rules). Upgrade your workspace for more alerts.",
                        "maxAlertRules", maxAlertRules
                ));
            }
        }
        CreateAlertRuleUseCase.CreateAlertRuleCommand cmd = new CreateAlertRuleUseCase.CreateAlertRuleCommand(
                request.clusterId(),
                request.workspaceId(),
                request.name(),
                request.metric(),
                request.comparisonOperator(),
                request.threshold(),
                request.severity()
        );
        AlertRuleAggregate rule = createAlertRuleUseCase.createAlertRule(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(AlertRuleResponse.fromDomain(rule));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AlertRuleResponse> getAlertRule(@PathVariable UUID id, Authentication authentication) {
        return getAlertRuleUseCase.getAlertRuleById(id)
                .map(rule -> {
                    if (!workspaceOwnershipGuard.canAccessWorkspace(rule.getWorkspaceId(), authentication)) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<AlertRuleResponse>build();
                    }
                    return ResponseEntity.ok(AlertRuleResponse.fromDomain(rule));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<AlertRuleResponse>> getByWorkspaceId(
            @PathVariable UUID workspaceId,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<AlertRuleResponse> list = getAlertRuleUseCase.getAlertRulesByWorkspaceId(workspaceId)
                .stream()
                .map(AlertRuleResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
