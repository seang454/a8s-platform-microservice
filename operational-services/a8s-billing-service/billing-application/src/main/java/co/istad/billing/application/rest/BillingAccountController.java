package co.istad.billing.application.rest;

import co.istad.billing.application.dto.BillingAccountResponse;
import co.istad.billing.application.dto.CreateBillingAccountRequest;
import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import co.istad.billing.service.port.input.CreateBillingAccountUseCase;
import co.istad.billing.service.port.input.GetBillingAccountUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/billing-accounts")
@RequiredArgsConstructor
public class BillingAccountController {

    private final CreateBillingAccountUseCase createBillingAccountUseCase;
    private final GetBillingAccountUseCase getBillingAccountUseCase;

    @PostMapping
    public ResponseEntity<BillingAccountResponse> createBillingAccount(@Valid @RequestBody CreateBillingAccountRequest request) {
        CreateBillingAccountUseCase.CreateBillingAccountCommand cmd = new CreateBillingAccountUseCase.CreateBillingAccountCommand(
                request.workspaceId(),
                request.userUuid()
        );
        BillingAccountAggregate created = createBillingAccountUseCase.createBillingAccount(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(BillingAccountResponse.fromDomain(created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BillingAccountResponse> getBillingAccount(@PathVariable UUID id) {
        return getBillingAccountUseCase.getBillingAccountById(id)
                .map(BillingAccountResponse::fromDomain)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<BillingAccountResponse> getByWorkspaceId(@PathVariable UUID workspaceId) {
        return getBillingAccountUseCase.getBillingAccountByWorkspaceId(workspaceId)
                .map(BillingAccountResponse::fromDomain)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
