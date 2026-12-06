package co.istad.iam_service.security;


import co.istad.iam_service.domain.Role;
import co.istad.iam_service.domain.User;
import co.istad.iam_service.feature.oauth2.JpaRegisteredClientRepository;
import co.istad.iam_service.feature.role.RoleRepository;
import co.istad.iam_service.feature.user.UserRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.OAuth2TokenFormat;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class SecurityInit {

    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final JpaRegisteredClientRepository jpaRegisteredClientRepository;
    private final JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void updateTableSchema() {
        try {
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN state TYPE TEXT");
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN attributes TYPE TEXT");
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN authorization_code_metadata TYPE TEXT");
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN access_token_metadata TYPE TEXT");
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN refresh_token_metadata TYPE TEXT");
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN oidc_id_token_metadata TYPE TEXT");
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN oidc_id_token_claims TYPE TEXT");
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN user_code_metadata TYPE TEXT");
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN device_code_metadata TYPE TEXT");
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN authorized_scopes TYPE TEXT");
            jdbcTemplate.execute("ALTER TABLE authorizations ALTER COLUMN access_token_scopes TYPE TEXT");
            log.info("Successfully ensured all authorizations columns are TEXT type in database.");
        } catch (Exception ex) {
            log.warn("Could not alter authorizations columns (may already be updated or table not ready): {}", ex.getMessage());
        }
    }

    private Role ensureRole(String roleName) {
        Role existing = roleRepository.findByName(roleName);
        if (existing != null) {
            return existing;
        }
        Role role = new Role();
        role.setName(roleName);
        Role saved = roleRepository.save(role);
        log.info("Initialized role '{}' with id={}", saved.getName(), saved.getId());
        return saved;
    }

    @PostConstruct
    public void init() {
        // 1. Always ensure the platform roles exist in the `roles` table first
        Role superAdminRole = ensureRole("SUPER_ADMIN");
        Role adminRole = ensureRole("ADMIN");
        Role ownerRole = ensureRole("OWNER");
        Role userRole = ensureRole("USER");

        // 2. Seed initial admin user if DB is empty
        if (userRepository.count() == 0) {
            User user1 = new User();
            user1.setUuid(UUID.randomUUID().toString());
            user1.setUsername("seang");
            user1.setPassword(passwordEncoder.encode("seang0405"));
            user1.setEmail("pengseangsim@gmail.com");
            user1.setDob(LocalDate.of(2004, 10, 8));
            user1.setGender("Male");
            user1.setProfileImage("https://i.pinimg.com/1200x/87/17/e1/8717e10f1de9cece362988c51616a4cd.jpg");
            user1.setCoverImage("https://i.pinimg.com/1200x/87/17/e1/8717e10f1de9cece362988c51616a4cd.jpg");
            user1.setFamilyName("PengSeang");
            user1.setGivenName("Sim");
            user1.setPhoneNumber("016901360");
            user1.setAccountNonExpired(true);
            user1.setAccountNonLocked(true);
            user1.setCredentialsNonExpired(true);
            user1.setIsEnabled(true);

            Set<Role> roles1 = new HashSet<>();
            roles1.add(superAdminRole);
            roles1.add(adminRole);
            roles1.add(userRole);
            user1.setRoles(roles1);

            User saved = userRepository.save(user1);
            log.info("Initialized default admin user '{}' (id={}, uuid={}) with roles SUPER_ADMIN, ADMIN, USER",
                    saved.getUsername(), saved.getId(), saved.getUuid());
            return;
        }

        // 3. Backfill roles on existing default admin user if user_roles was empty
        userRepository.findByUsername("seang").ifPresent(existingAdmin -> {
            if (existingAdmin.getRoles() == null || existingAdmin.getRoles().isEmpty()) {
                Set<Role> roles = new HashSet<>();
                roles.add(superAdminRole);
                roles.add(adminRole);
                roles.add(userRole);
                existingAdmin.setRoles(roles);
                userRepository.save(existingAdmin);
                log.info("Backfilled SUPER_ADMIN, ADMIN, USER roles for existing user '{}'", existingAdmin.getUsername());
            }
        });
    }

    @PostConstruct
    void initOAuth2() {

        TokenSettings tokenSettings = TokenSettings.builder()
                .accessTokenFormat(OAuth2TokenFormat.SELF_CONTAINED)
                .accessTokenTimeToLive(Duration.ofDays(3))
                .reuseRefreshTokens(false) // refresh token rotation
                .refreshTokenTimeToLive(Duration.ofDays(5))
                .build();

        ClientSettings clientSettings = ClientSettings.builder()
                .requireProofKey(false)
                .requireAuthorizationConsent(false)
                .build();

        var itpStandard = RegisteredClient.withId("itp-standard")
                .clientId("itp-standard")
                .clientSecret(passwordEncoder.encode("qwerqwer")) // store in secret manager
                .scopes(scopes -> {
                    scopes.add(OidcScopes.OPENID); // required!
                    scopes.add(OidcScopes.PROFILE);
                    scopes.add(OidcScopes.EMAIL);
                })
                .redirectUris(uris -> {
                    uris.add("http://localhost:9090/login/oauth2/code/itp-standard");
                    uris.add("http://localhost:9999/login/oauth2/code/itp-standard");
                    uris.add("http://localhost:9090");
                    uris.add("https://cstad.edu.kh/");
                    uris.add("http://localhost:3000/api/auth/callback/keycloak");
                    uris.add("http://localhost:9990/api/auth/callback/keycloak");
                    uris.add("http://127.0.0.1:3000/api/auth/callback/keycloak");
                    uris.add("http://127.0.0.1:9990/api/auth/callback/keycloak");
                    uris.add("http://localhost:3000/api/auth/oauth2/callback/keycloak");
                    uris.add("http://localhost:9990/api/auth/oauth2/callback/keycloak");
                    uris.add("http://127.0.0.1:3000/api/auth/oauth2/callback/keycloak");
                    uris.add("http://127.0.0.1:9990/api/auth/oauth2/callback/keycloak");
                })
                .postLogoutRedirectUris(uris -> {
                    uris.add("http://localhost:9090");
                })
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)//TODO: grant_type:client_credentials, client_id & client_secret, redirect_uri
                .authorizationGrantTypes(grantTypes -> {
                    grantTypes.add(AuthorizationGrantType.AUTHORIZATION_CODE);
                    grantTypes.add(AuthorizationGrantType.REFRESH_TOKEN);
                    grantTypes.add(AuthorizationGrantType.CLIENT_CREDENTIALS);
                })
                .clientSettings(clientSettings)
                .tokenSettings(tokenSettings)
                .build();

        var itpFrontBff = RegisteredClient.withId("itp-frontbff")
                .clientId("itp-frontbff")
                .clientSecret(passwordEncoder.encode("qwerqwer")) // store in secret manager
                .scopes(scopes -> {
                    scopes.add(OidcScopes.OPENID); // required!
                    scopes.add(OidcScopes.PROFILE);
                    scopes.add(OidcScopes.EMAIL);
                })

                // I authorize my IAM server to redirect the user to these specific URLs after they log in.
                // =========================================================================
                // Authorized OAuth2 Redirect URIs (Whitelist)
                // -------------------------------------------------------------------------
                // Security Purpose:
                // Prevents Open Redirector attacks by strictly whitelisting where the IAM
                // server is allowed to send the authorization code and user after login.
                //
                // 1. /login/oauth2/code/itp-frontbff:
                //    - The primary OAuth2 Callback endpoint on front-bff (port :9990).
                //    - Immediately after successful login on :9090, the IAM redirects here
                //      with '?code=...', allowing Spring Security on the BFF to exchange
                //      it for the real JWT access/refresh tokens.
                //    - MUST match character-for-character with front-bff's application.yaml.
                //
                // 2. http://localhost:9990:
                //    - The post-login base landing page and post-logout redirect destination.
                // =========================================================================
                .redirectUris(uris -> {
                    uris.add("http://localhost:9990/login/oauth2/code/itp-frontbff");
                    uris.add("http://localhost:9990");
                    uris.add("https://app.seang.shop/login/oauth2/code/itp-frontbff");
                    uris.add("https://app.seang.shop");
                })
                .postLogoutRedirectUris(uris -> {
                    uris.add("http://localhost:9990");
                    uris.add("https://app.seang.shop");
                })
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)//TODO: grant_type:client_credentials, client_id & client_secret, redirect_uri
                .authorizationGrantTypes(grantTypes -> {
                    grantTypes.add(AuthorizationGrantType.AUTHORIZATION_CODE);
                })
                .clientSettings(clientSettings)
                .tokenSettings(tokenSettings)
                .build();

        var itpAdminBff = RegisteredClient.withId("itp-adminbff")
                .clientId("itp-adminbff")
                .clientSecret(passwordEncoder.encode("qwerqwer")) // store in secret manager
                .scopes(scopes -> {
                    scopes.add(OidcScopes.OPENID); // required!
                    scopes.add(OidcScopes.PROFILE);
                    scopes.add(OidcScopes.EMAIL);
                })
                .redirectUris(uris -> {
                    uris.add("http://localhost:9991/login/oauth2/code/itp-adminbff");
                    uris.add("http://localhost:9991");
                    uris.add("https://admin.seang.shop/login/oauth2/code/itp-adminbff");
                    uris.add("https://admin.seang.shop");
                })

                // This the {baseUrl} that we use to Redirect to this URL "http://localhost:9991" when do the OIDC logout after
                .postLogoutRedirectUris(uris -> {
                    uris.add("http://localhost:9991");
                    uris.add("https://admin.seang.shop");
                })
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)//TODO: grant_type:client_credentials, client_id & client_secret, redirect_uri
                .authorizationGrantTypes(grantTypes -> {
                    grantTypes.add(AuthorizationGrantType.AUTHORIZATION_CODE);
                })
                .clientSettings(clientSettings)
                .tokenSettings(tokenSettings)
                .build();

        RegisteredClient registeredClient = jpaRegisteredClientRepository.findByClientId("itp-standard");
        log.info("Registered client: {}", registeredClient);
        if (registeredClient != null) {
            itpStandard = RegisteredClient.from(itpStandard)
                    .id(registeredClient.getId())
                    .build();
        }

        RegisteredClient registeredClient2 = jpaRegisteredClientRepository.findByClientId("itp-frontbff");
        log.info("Registered client 2: {}", registeredClient2);
        if (registeredClient2 != null) {
            itpFrontBff = RegisteredClient.from(itpFrontBff)
                    .id(registeredClient2.getId())
                    .build();
        }

        RegisteredClient registeredClient3 = jpaRegisteredClientRepository.findByClientId("itp-adminbff");
        log.info("Registered client 3: {}", registeredClient3);
        if (registeredClient3 != null) {
            itpAdminBff = RegisteredClient.from(itpAdminBff)
                    .id(registeredClient3.getId())
                    .build();
        }

        jpaRegisteredClientRepository.save(itpStandard);
        jpaRegisteredClientRepository.save(itpFrontBff);
        jpaRegisteredClientRepository.save(itpAdminBff);
        log.info("Updated and saved OAuth2 clients: itp-standard, itp-frontbff, itp-adminbff");

    }

}
