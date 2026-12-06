package co.istad.a8scommonsecurity.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Verifies that a workspaceId belongs to the authenticated caller's JWT.
 * - ADMIN / SUPER_ADMIN: always allowed.
 * - Fast path: if callerUserId == workspaceId, allowed immediately.
 * - Multi-workspace path: verifies via workspace-query-service using the caller's own Bearer JWT
 *   (cached briefly per (callerUserId, workspaceId)).
 */
public class WorkspaceOwnershipGuard {

    private static final long ALLOW_CACHE_TTL_SECONDS = 60;
    private static final long DENY_CACHE_TTL_SECONDS = 15;

    private final String gatewayBaseUrl;
    private final HttpClient httpClient;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    private record CacheEntry(boolean allowed, Instant expiresAt) {}

    public WorkspaceOwnershipGuard(
            @Value("${a8s.security.workspace-verify-base-url:http://localhost:8080}") String gatewayBaseUrl
    ) {
        this.gatewayBaseUrl = gatewayBaseUrl != null ? gatewayBaseUrl.replaceAll("/+$", "") : "http://localhost:8080";
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    public boolean canAccessWorkspace(UUID workspaceId, Authentication authentication) {
        if (TenantSecurityUtils.isAdmin(authentication)) {
            return true;
        }
        if (workspaceId == null) {
            return false;
        }
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) {
            return false;
        }
        if (callerUserId.equals(workspaceId)) {
            return true;
        }

        String cacheKey = callerUserId + ":" + workspaceId;
        CacheEntry cached = cache.get(cacheKey);
        Instant now = Instant.now();
        if (cached != null && now.isBefore(cached.expiresAt())) {
            return cached.allowed();
        }

        String tokenValue = extractBearerToken(authentication);
        if (tokenValue == null || tokenValue.isBlank()) {
            return false;
        }

        boolean allowed = verifyViaWorkspaceQuery(workspaceId, tokenValue);
        cache.put(cacheKey, new CacheEntry(
                allowed,
                now.plusSeconds(allowed ? ALLOW_CACHE_TTL_SECONDS : DENY_CACHE_TTL_SECONDS)
        ));
        return allowed;
    }

    public boolean canAccessProject(UUID projectId, Authentication authentication) {
        if (TenantSecurityUtils.isAdmin(authentication)) {
            return true;
        }
        if (projectId == null) {
            return false;
        }
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) {
            return false;
        }

        String cacheKey = "proj:" + callerUserId + ":" + projectId;
        CacheEntry cached = cache.get(cacheKey);
        Instant now = Instant.now();
        if (cached != null && now.isBefore(cached.expiresAt())) {
            return cached.allowed();
        }

        String tokenValue = extractBearerToken(authentication);
        if (tokenValue == null || tokenValue.isBlank()) {
            return false;
        }

        boolean allowed = verifyViaEndpoint("/api/v1/projects/" + projectId, tokenValue);
        cache.put(cacheKey, new CacheEntry(
                allowed,
                now.plusSeconds(allowed ? ALLOW_CACHE_TTL_SECONDS : DENY_CACHE_TTL_SECONDS)
        ));
        return allowed;
    }

    private boolean verifyViaWorkspaceQuery(UUID workspaceId, String bearerToken) {
        return verifyViaEndpoint("/api/v1/workspaces/" + workspaceId, bearerToken);
    }

    private boolean verifyViaEndpoint(String path, String bearerToken) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(gatewayBaseUrl + path))
                    .timeout(Duration.ofSeconds(4))
                    .header("Authorization", "Bearer " + bearerToken)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            return response.statusCode() >= 200 && response.statusCode() < 300;
        } catch (Exception ignored) {
            return false;
        }
    }

    private String extractBearerToken(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getTokenValue();
        }
        return null;
    }
}
