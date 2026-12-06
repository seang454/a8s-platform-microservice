package co.istad.a8scommonsecurity.util;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.UUID;

/**
 * Shared JWT identity & tenant-isolation helper for all A8S microservices.
 */
public final class TenantSecurityUtils {

    private TenantSecurityUtils() {}

    public static UUID resolveCallerUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            for (String claim : List.of("uuid", "userId", "sub")) {
                String value = jwt.getClaimAsString(claim);
                if (value != null && !value.isBlank()) {
                    try {
                        return UUID.fromString(value.trim());
                    } catch (IllegalArgumentException ignored) {
                        // Try next claim
                    }
                }
            }
        }
        return null;
    }

    public static String resolveCallerUsername(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String preferred = jwt.getClaimAsString("preferred_username");
            if (preferred != null && !preferred.isBlank()) {
                return preferred.trim();
            }
            return jwt.getSubject();
        }
        return authentication != null ? authentication.getName() : null;
    }

    public static boolean isAdmin(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> {
                    String role = a.getAuthority();
                    return "ROLE_ADMIN".equalsIgnoreCase(role)
                            || "ROLE_SUPER_ADMIN".equalsIgnoreCase(role)
                            || "ADMIN".equalsIgnoreCase(role)
                            || "SUPER_ADMIN".equalsIgnoreCase(role);
                });
    }

    public static boolean canAccessOwner(UUID ownerId, Authentication authentication) {
        if (isAdmin(authentication)) {
            return true;
        }
        UUID callerUserId = resolveCallerUserId(authentication);
        return callerUserId != null && callerUserId.equals(ownerId);
    }

    public static boolean canAccessOwner(String ownerId, Authentication authentication) {
        if (isAdmin(authentication)) {
            return true;
        }
        if (ownerId == null || ownerId.isBlank()) {
            return false;
        }
        UUID callerUserId = resolveCallerUserId(authentication);
        if (callerUserId != null && callerUserId.toString().equalsIgnoreCase(ownerId.trim())) {
            return true;
        }
        String username = resolveCallerUsername(authentication);
        return username != null && username.equalsIgnoreCase(ownerId.trim());
    }
}
