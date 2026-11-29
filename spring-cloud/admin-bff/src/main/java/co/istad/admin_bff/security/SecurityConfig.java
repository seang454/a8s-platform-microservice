package co.istad.admin_bff.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.client.oidc.web.server.logout.OidcClientInitiatedServerLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.logout.ServerLogoutSuccessHandler;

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

                // 2. Monitoring & Public Landing Page
                .pathMatchers("/", "/actuator/**").permitAll()

                // 3. Admin session endpoints and proxied API calls require authentication
                .pathMatchers("/auth/**", "/api/v1/**").authenticated()

                // 4. Default: allow browser navigation to frontend pages (which can check auth client-side)
                .anyExchange().permitAll()
        );

        http.csrf(ServerHttpSecurity.CsrfSpec::disable);
        http.formLogin(ServerHttpSecurity.FormLoginSpec::disable);
        http.httpBasic(ServerHttpSecurity.HttpBasicSpec::disable);

        // OAuth2 Login with IAM service
        http.oauth2Login(Customizer.withDefaults());

        // Single Sign-Out (OIDC Logout) across BFF and IAM
        http.logout(logoutSpec -> logoutSpec
                .logoutSuccessHandler(oidcLogoutSuccessHandler(clientRegistrationRepository))
        );

        return http.build();
    }

    /**
     * OIDC Logout: Clears the Admin BFF session cookie and notifies IAM server (:9090)
     * to invalidate the user session, providing a true Single Sign-Out.
     */
    private ServerLogoutSuccessHandler oidcLogoutSuccessHandler(ReactiveClientRegistrationRepository clientRegistrationRepository) {
        OidcClientInitiatedServerLogoutSuccessHandler handler =
                new OidcClientInitiatedServerLogoutSuccessHandler(clientRegistrationRepository);
        handler.setPostLogoutRedirectUri("{baseUrl}");
        return handler;
    }
}
