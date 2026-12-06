package co.istad.billing.application.rest;

import co.istad.a8scommonsecurity.util.TenantSecurityUtils;
import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.billing.application.dto.BillingAccountResponse;
import co.istad.billing.application.dto.CreateBillingAccountRequest;
import co.istad.billing.domain.aggregate.BillingAccountAggregate;
import co.istad.billing.service.port.input.CreateBillingAccountUseCase;
import co.istad.billing.service.port.input.GetBillingAccountUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/billing-accounts")
@RequiredArgsConstructor
public class BillingAccountController {

    private final CreateBillingAccountUseCase createBillingAccountUseCase;
    private final GetBillingAccountUseCase getBillingAccountUseCase;
    private final WorkspaceOwnershipGuard workspaceOwnershipGuard;

    @PostMapping
    public ResponseEntity<BillingAccountResponse> createBillingAccount(
            @Valid @RequestBody CreateBillingAccountRequest request,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(request.workspaceId(), authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        UUID ownerUserUuid = (!TenantSecurityUtils.isAdmin(authentication) && callerUserId != null)
                ? callerUserId
                : request.userUuid();
        CreateBillingAccountUseCase.CreateBillingAccountCommand cmd = new CreateBillingAccountUseCase.CreateBillingAccountCommand(
                request.workspaceId(),
                ownerUserUuid
        );
        BillingAccountAggregate created = createBillingAccountUseCase.createBillingAccount(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(BillingAccountResponse.fromDomain(created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BillingAccountResponse> getBillingAccount(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        return getBillingAccountUseCase.getBillingAccountById(id)
                .map(account -> {
                    if (!TenantSecurityUtils.canAccessOwner(account.getUserUuid(), authentication)) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<BillingAccountResponse>build();
                    }
                    return ResponseEntity.ok(BillingAccountResponse.fromDomain(account));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<BillingAccountResponse> getByWorkspaceId(
            @PathVariable UUID workspaceId,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(workspaceId, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return getBillingAccountUseCase.getBillingAccountByWorkspaceId(workspaceId)
                .map(account -> {
                    if (!TenantSecurityUtils.canAccessOwner(account.getUserUuid(), authentication)) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN).<BillingAccountResponse>build();
                    }
                    return ResponseEntity.ok(BillingAccountResponse.fromDomain(account));
                })
                .orElse(ResponseEntity.notFound().build());
    }
}
