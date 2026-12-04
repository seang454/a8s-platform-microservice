package co.istad.gateway_server.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    @Order(1)
    public SecurityWebFilterChain agentEndpointsSecurity(ServerHttpSecurity http) {
        return http
                .securityMatcher(ServerWebExchangeMatchers.pathMatchers(
                        "/api/v1/clusters/install-agent.yaml",
                        "/api/v1/clusters/agent/ws",
                        "/api/v1/agent/connect",
                        "/ws/notifications",
                        "/ws/notifications/**"
                ))
                .authorizeExchange(exchange -> exchange.anyExchange().permitAll())
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .build();
    }

    @Bean
    @Order(2)
    public SecurityWebFilterChain webSecurity(ServerHttpSecurity http) {
        http
                .authorizeExchange(exchange -> exchange
                        // 1. Public monitoring & fallback endpoints
                        .pathMatchers(
                                "/actuator/**",
                                "/fallback/**",
                                "/favicon.ico"
                        ).permitAll()

                        // 2. Public IAM authentication & OIDC endpoints (routed to iam-service)
                        .pathMatchers(
                                "/oauth2/**",
                                "/login/**",
                                "/.well-known/**",
                                "/api/v1/auth/**"
                        ).permitAll()

                        // 2b. Cluster Agent endpoints (authenticated by cluster agentToken)
                        .pathMatchers(
                                "/api/v1/clusters/install-agent.yaml",
                                "/api/v1/clusters/agent/ws",
                                "/api/v1/agent/connect"
                        ).permitAll()

                        // 3. All microservice APIs require a valid Bearer JWT
                        .anyExchange().authenticated()
                )
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)

                // Enforce OAuth2 JWT Resource Server validation at the edge
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));

        return http.build();
    }
}
