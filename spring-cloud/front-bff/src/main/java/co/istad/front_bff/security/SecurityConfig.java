package co.istad.front_bff.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.oidc.web.server.logout.OidcClientInitiatedServerLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.logout.ServerLogoutSuccessHandler;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import reactor.core.publisher.Mono;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain webSecurity(ServerHttpSecurity http,
                                              ReactiveClientRegistrationRepository clientRegistrationRepository) {

        http.authorizeExchange(exchange -> exchange
                // 1. Static assets and Next.js frontend scripts
                .pathMatchers(
                        "/_next/**",
                        "/static/**",
                        "/favicon.ico",
                        "/**/*.css",
                        "/**/*.js",
                        "/**/*.svg",
                        "/**/*.png",
                        "/**/*.jpg",
                        "/**/*.ico"
                ).permitAll()

                // 2. Monitoring, Public Landing Page, Auth status probe & token-gated agent manifest
                .pathMatchers("/", "/actuator/**", "/auth/is-authenticated", "/api/v1/clusters/install-agent.yaml").permitAll()

                // 3. User session endpoints require BFF authentication
                .pathMatchers("/auth/**").authenticated()

                // 4. Proxied API calls accept either an authenticated BFF session or a Bearer token (validated by gateway-server)
                .pathMatchers("/api/v1/**", "/api/backups/**")
                .access((authentication, context) -> {
                    String authHeader = context.getExchange().getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
                    if (authHeader != null && authHeader.startsWith("Bearer ")) {
                        return Mono.just(new AuthorizationDecision(true));
                    }
                    return authentication
                            .map(auth -> (AuthorizationResult) new AuthorizationDecision(auth.isAuthenticated()))
                            .defaultIfEmpty(new AuthorizationDecision(false));
                })

                // 5. Default: allow browser navigation to frontend pages (which can check auth client-side)
                .anyExchange().permitAll()
        );

        http.csrf(ServerHttpSecurity.CsrfSpec::disable);
        http.formLogin(ServerHttpSecurity.FormLoginSpec::disable);
        http.httpBasic(ServerHttpSecurity.HttpBasicSpec::disable);

        // OAuth2 Login with IAM service
        http.oauth2Login(Customizer.withDefaults());

        // Single Sign-Out (OIDC Logout) across BFF and IAM (accept both GET and POST /logout without confirmation page)
        http.logout(logoutSpec -> logoutSpec
                .requiresLogout(ServerWebExchangeMatchers.pathMatchers("/logout"))
                .logoutSuccessHandler(oidcLogoutSuccessHandler(clientRegistrationRepository))
        );

        return http.build();
    }

    /**
     * OIDC Logout: Clears the BFF session cookie and notifies IAM server (:9090)
     * to invalidate the user session, providing a true Single Sign-Out.
     */
    private ServerLogoutSuccessHandler oidcLogoutSuccessHandler(ReactiveClientRegistrationRepository clientRegistrationRepository) {
        OidcClientInitiatedServerLogoutSuccessHandler handler =
                new OidcClientInitiatedServerLogoutSuccessHandler(clientRegistrationRepository);
        handler.setPostLogoutRedirectUri("{baseUrl}");
        return handler;
    }
}
