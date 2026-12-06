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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shared Plan Entitlement Guard for all A8S microservices.
 * Fetches live plan tier, features, and limits from a8s-billing-service
 * (/api/v1/workspaces/entitlements) with a 30-second per-user cache.
 * ADMIN / SUPER_ADMIN bypass all plan restrictions.
 */
public class PlanEntitlementGuard {

    private static final long CACHE_TTL_SECONDS = 30;
    private static final Pattern PLAN_TIER_PATTERN = Pattern.compile("\"planTier\"\\s*:\\s*\"([^\"]+)\"");

    private final String billingBaseUrl;
    private final HttpClient httpClient;
    private final Map<UUID, CachedEntitlement> cache = new ConcurrentHashMap<>();

    private record CachedEntitlement(String planTier, String rawJson, Instant expiresAt) {}

    public PlanEntitlementGuard(
            @Value("${a8s.security.billing-base-url:http://localhost:20270}") String billingBaseUrl
    ) {
        this.billingBaseUrl = billingBaseUrl != null ? billingBaseUrl.replaceAll("/+$", "") : "http://localhost:20270";
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    public String getPlanTier(Authentication authentication) {
        if (TenantSecurityUtils.isAdmin(authentication)) {
            return "PREMIUM";
        }
        CachedEntitlement ent = resolveEntitlement(authentication);
        return ent != null ? ent.planTier() : "FREE";
    }

    public boolean hasFeature(Authentication authentication, String featureKey) {
        if (TenantSecurityUtils.isAdmin(authentication)) {
            return true;
        }
        CachedEntitlement ent = resolveEntitlement(authentication);
        if (ent != null && ent.rawJson() != null) {
            Pattern p = Pattern.compile("\"" + Pattern.quote(featureKey) + "\"\\s*:\\s*(true|false)");
            Matcher m = p.matcher(ent.rawJson());
            if (m.find()) {
                return Boolean.parseBoolean(m.group(1));
            }
        }
        String tier = ent != null ? ent.planTier() : "FREE";
        return defaultFeatureForTier(tier, featureKey);
    }

    public int getLimit(Authentication authentication, String limitKey, int fallback) {
        if (TenantSecurityUtils.isAdmin(authentication)) {
            return -1;
        }
        CachedEntitlement ent = resolveEntitlement(authentication);
        if (ent != null && ent.rawJson() != null) {
            Pattern p = Pattern.compile("\"" + Pattern.quote(limitKey) + "\"\\s*:\\s*(-?\\d+)");
            Matcher m = p.matcher(ent.rawJson());
            if (m.find()) {
                try {
                    return Integer.parseInt(m.group(1));
                } catch (NumberFormatException ignored) {}
            }
        }
        return fallback;
    }

    public void evictCache(UUID userUuid) {
        if (userUuid != null) {
            cache.remove(userUuid);
        }
    }

    private CachedEntitlement resolveEntitlement(Authentication authentication) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) {
            return null;
        }
        Instant now = Instant.now();
        CachedEntitlement cached = cache.get(callerUserId);
        if (cached != null && now.isBefore(cached.expiresAt())) {
            return cached;
        }

        String token = extractBearerToken(authentication);
        if (token == null || token.isBlank()) {
            return new CachedEntitlement("FREE", null, now.plusSeconds(10));
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(billingBaseUrl + "/api/v1/workspaces/entitlements"))
                    .timeout(Duration.ofSeconds(4))
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300 && response.body() != null) {
                String body = response.body();
                Matcher m = PLAN_TIER_PATTERN.matcher(body);
                String tier = m.find() ? m.group(1).toUpperCase() : "FREE";
                CachedEntitlement entry = new CachedEntitlement(tier, body, now.plusSeconds(CACHE_TTL_SECONDS));
                cache.put(callerUserId, entry);
                return entry;
            }
        } catch (Exception ignored) {
            // If billing-service is temporarily unreachable, fall back to FREE safely
        }
        return new CachedEntitlement("FREE", null, now.plusSeconds(10));
    }

    private boolean defaultFeatureForTier(String tier, String featureKey) {
        int rank = switch (tier != null ? tier.toUpperCase() : "FREE") {
            case "EDUCATION", "EDU" -> 1;
            case "PLUS" -> 2;
            case "PRO" -> 3;
            case "PREMIUM", "ENTERPRISE" -> 4;
            default -> 0;
        };
        return switch (featureKey) {
            case "MONOLITHIC_DEPLOYMENT", "AUTOMATED_ALERTING" -> true;
            case "SINGLE_DATABASE_BASIC", "AUTOMATED_BACKUP", "MULTI_DOMAIN_ROUTING" -> rank >= 1;
            case "MICROSERVICE_ROUTING", "ADVANCED_ANALYTICS", "PRIORITY_SUPPORT" -> rank >= 3;
            case "DATABASE_CLUSTER", "CUSTOM_STORAGE", "DEDICATED_ACCOUNT_MANAGER" -> rank >= 4;
            default -> false;
        };
    }

    private String extractBearerToken(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getTokenValue();
        }
        return null;
    }
}
