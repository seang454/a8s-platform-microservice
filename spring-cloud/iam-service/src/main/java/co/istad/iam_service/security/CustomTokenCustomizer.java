package co.istad.iam_service.security;

import co.istad.iam_service.feature.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class CustomTokenCustomizer implements OAuth2TokenCustomizer<JwtEncodingContext> {

    private final UserRepository userRepository;

    @Override
    public void customize(JwtEncodingContext context) {
        Authentication principal = context.getPrincipal();
        if (principal == null || principal.getName() == null) {
            return;
        }

        String username = principal.getName();
        Set<String> roles = new LinkedHashSet<>();
        Set<String> authorities = new LinkedHashSet<>();

        for (GrantedAuthority authority : principal.getAuthorities()) {
            if (authority != null && authority.getAuthority() != null && !authority.getAuthority().isBlank()) {
                authorities.add(authority.getAuthority().trim());
            }
        }

        userRepository.findByUsername(username).ifPresent(user -> {
            if (user.getRoles() != null) {
                user.getRoles().forEach(role -> {
                    if (role != null && role.getName() != null && !role.getName().isBlank()) {
                        String roleName = role.getName().trim();
                        roles.add(roleName);
                        authorities.add(roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName);
                    }
                    if (role != null && role.getPermissions() != null) {
                        role.getPermissions().forEach(permission -> {
                            if (permission != null && permission.getName() != null && !permission.getName().isBlank()) {
                                authorities.add(permission.getName().trim());
                            }
                        });
                    }
                });
            }

            boolean isIdToken = OidcParameterNames.ID_TOKEN.equals(context.getTokenType().getValue());
            boolean isAccessToken = OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType());

            if (isIdToken || isAccessToken) {
                if (user.getUuid() != null) {
                    context.getClaims().claim("uuid", user.getUuid());
                }
                context.getClaims().claim("preferred_username", user.getUsername());
                if (user.getEmail() != null) {
                    context.getClaims().claim("email", user.getEmail());
                }
                if (user.getFamilyName() != null) {
                    context.getClaims().claim("family_name", user.getFamilyName());
                }
                if (user.getGivenName() != null) {
                    context.getClaims().claim("given_name", user.getGivenName());
                    context.getClaims().claim("name",
                            (user.getGivenName() + " " + (user.getFamilyName() != null ? user.getFamilyName() : "")).trim());
                }
                if (user.getProfileImage() != null) {
                    context.getClaims().claim("profile_image", user.getProfileImage());
                }
                context.getClaims().claim("roles", new ArrayList<>(roles));
                context.getClaims().claim("authorities", new ArrayList<>(authorities));
            }
        });
    }
}
