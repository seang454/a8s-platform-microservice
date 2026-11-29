package co.istad.monitoring.application.rest;

import co.istad.monitoring.application.dto.AlertRuleResponse;
import co.istad.monitoring.application.dto.CreateAlertRuleRequest;
import co.istad.monitoring.domain.aggregate.AlertRuleAggregate;
import co.istad.monitoring.service.port.input.CreateAlertRuleUseCase;
import co.istad.monitoring.service.port.input.GetAlertRuleUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping({"/api/v1/alert-rules", "/api/v1/alerts"})
@RequiredArgsConstructor
public class AlertRuleController {

    private final CreateAlertRuleUseCase createAlertRuleUseCase;
    private final GetAlertRuleUseCase getAlertRuleUseCase;

    @PostMapping
    public ResponseEntity<AlertRuleResponse> createAlertRule(@Valid @RequestBody CreateAlertRuleRequest request) {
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
    public ResponseEntity<AlertRuleResponse> getAlertRule(@PathVariable UUID id) {
        return getAlertRuleUseCase.getAlertRuleById(id)
                .map(AlertRuleResponse::fromDomain)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<AlertRuleResponse>> getByWorkspaceId(@PathVariable UUID workspaceId) {
        List<AlertRuleResponse> list = getAlertRuleUseCase.getAlertRulesByWorkspaceId(workspaceId)
                .stream()
                .map(AlertRuleResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
