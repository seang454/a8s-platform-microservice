package co.istad.secret.application.rest;

import co.istad.secret.application.dto.CreateSecretReferenceRequest;
import co.istad.secret.application.dto.SecretReferenceResponse;
import co.istad.secret.domain.aggregate.SecretReferenceAggregate;
import co.istad.secret.service.port.input.CreateSecretReferenceUseCase;
import co.istad.secret.service.port.input.GetSecretReferenceUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/secrets")
@RequiredArgsConstructor
public class SecretReferenceController {

    private final CreateSecretReferenceUseCase createSecretReferenceUseCase;
    private final GetSecretReferenceUseCase getSecretReferenceUseCase;

    @PostMapping
    public ResponseEntity<SecretReferenceResponse> createSecret(@Valid @RequestBody CreateSecretReferenceRequest request) {
        CreateSecretReferenceUseCase.CreateSecretReferenceCommand cmd = new CreateSecretReferenceUseCase.CreateSecretReferenceCommand(
                request.workspaceId(),
                request.secretKey(),
                request.vaultPath(),
                request.description()
        );
        SecretReferenceAggregate created = createSecretReferenceUseCase.createSecretReference(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(SecretReferenceResponse.fromDomain(created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SecretReferenceResponse> getSecret(@PathVariable UUID id) {
        return getSecretReferenceUseCase.getSecretById(id)
                .map(SecretReferenceResponse::fromDomain)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<List<SecretReferenceResponse>> getByWorkspaceId(@PathVariable UUID workspaceId) {
        List<SecretReferenceResponse> list = getSecretReferenceUseCase.getSecretsByWorkspaceId(workspaceId)
                .stream()
                .map(SecretReferenceResponse::fromDomain)
                .toList();
        return ResponseEntity.ok(list);
    }
}
