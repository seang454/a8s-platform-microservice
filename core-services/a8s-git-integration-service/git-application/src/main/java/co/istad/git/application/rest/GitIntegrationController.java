package co.istad.git.application.rest;

import co.istad.a8scommonsecurity.util.TenantSecurityUtils;
import co.istad.a8scommonsecurity.util.WorkspaceOwnershipGuard;
import co.istad.git.application.dto.GitIntegrationResponse;
import co.istad.git.application.dto.LinkGitRequest;
import co.istad.git.domain.aggregate.GitIntegrationAggregate;
import co.istad.git.service.port.input.GitProviderAccountUseCase;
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
    private final GitProviderAccountUseCase gitProviderAccountUseCase;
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
    public ResponseEntity<java.util.Map<String, Object>> getProviderState(
            @PathVariable String provider,
            Authentication authentication) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        return ResponseEntity.ok(gitProviderAccountUseCase.getProviderState(callerUserId, provider));
    }

    @GetMapping("/{provider}/token")
    public ResponseEntity<java.util.Map<String, Object>> getProviderAccessToken(
            @PathVariable String provider,
            Authentication authentication) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(gitProviderAccountUseCase.getProviderAccessToken(callerUserId, provider));
    }

    @PostMapping("/{provider}/connect")
    public ResponseEntity<java.util.Map<String, Object>> connectProvider(
            @PathVariable String provider,
            @RequestBody(required = false) java.util.Map<String, Object> body,
            Authentication authentication) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String installationId = body != null && body.get("installationId") != null ? String.valueOf(body.get("installationId")) : null;
        String code = body != null && body.get("code") != null ? String.valueOf(body.get("code")) : null;
        String redirectUri = body != null && body.get("redirectUri") != null ? String.valueOf(body.get("redirectUri")) : null;
        String accessLevel = body != null && body.get("accessLevel") != null ? String.valueOf(body.get("accessLevel")) : "private";
        return ResponseEntity.ok(gitProviderAccountUseCase.connectProvider(
                callerUserId, provider, installationId, code, redirectUri, accessLevel
        ));
    }

    @DeleteMapping("/{provider}")
    public ResponseEntity<java.util.Map<String, Object>> disconnectProvider(
            @PathVariable String provider,
            Authentication authentication) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        gitProviderAccountUseCase.disconnectProvider(callerUserId, provider);
        return ResponseEntity.ok(java.util.Map.of("status", "ok", "provider", provider));
    }
}
