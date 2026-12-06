package co.istad.git.application.rest;

import co.istad.a8scommonsecurity.util.TenantSecurityUtils;
import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.git.application.dto.GitIntegrationResponse;
import co.istad.git.application.dto.LinkGitRequest;
import co.istad.git.domain.aggregate.GitIntegrationAggregate;
import co.istad.git.service.port.input.LinkGitRepositoryUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping({"/api/v1/git", "/api/v1/git-integrations"})
@RequiredArgsConstructor
public class GitIntegrationController {

    private final LinkGitRepositoryUseCase linkGitRepositoryUseCase;
    private final WorkspaceOwnershipGuard workspaceOwnershipGuard;

    @PostMapping("/link")
    public ResponseEntity<GitIntegrationResponse> linkRepository(
            @Valid @RequestBody LinkGitRequest request,
            Authentication authentication
    ) {
        if (!workspaceOwnershipGuard.canAccessWorkspace(request.workspaceId(), authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        UUID ownerUserUuid = (!TenantSecurityUtils.isAdmin(authentication) && callerUserId != null)
                ? callerUserId
                : request.userUuid();
        LinkGitRepositoryUseCase.LinkGitRepositoryCommand command = new LinkGitRepositoryUseCase.LinkGitRepositoryCommand(
                request.workspaceId(),
                ownerUserUuid,
                request.provider(),
                request.repositoryUrl(),
                request.defaultBranch()
        );
        GitIntegrationAggregate aggregate = linkGitRepositoryUseCase.linkRepository(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(GitIntegrationResponse.from(aggregate));
    }

    @GetMapping("/{provider}/state")
    public ResponseEntity<java.util.Map<String, Object>> getProviderState(@PathVariable String provider) {
        return ResponseEntity.ok(java.util.Map.of(
                "status", "connect-required",
                "repositories", java.util.List.of(),
                "message", "Connect " + provider + " to load repositories for this workspace."
        ));
    }

    @PostMapping("/{provider}/connect")
    public ResponseEntity<java.util.Map<String, Object>> connectProvider(
            @PathVariable String provider,
            @RequestBody(required = false) java.util.Map<String, Object> body) {
        return ResponseEntity.ok(java.util.Map.of(
                "status", "connected",
                "provider", provider,
                "message", "Provider " + provider + " connected successfully."
        ));
    }
}
