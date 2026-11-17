package co.istad.dara.admin_bff.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain webSecurity(ServerHttpSecurity http){

        http.authorizeExchange(exchange -> exchange
               .pathMatchers("/account/public/**").permitAll()
                .pathMatchers("/").permitAll()
//                // 👇 ADD THESE LINES to permit Next.js CSS, JS and static files:
                .pathMatchers("/_next/**").permitAll()
                .pathMatchers("/favicon.ico", "/**/*.svg", "/**/*.png", "/**/*.jpg").permitAll()
                .anyExchange().authenticated()
        );

        http.csrf(ServerHttpSecurity.CsrfSpec::disable);
        http.formLogin(ServerHttpSecurity.FormLoginSpec::disable);
        http.httpBasic(ServerHttpSecurity.HttpBasicSpec::disable);
//        http.logout(ServerHttpSecurity.LogoutSpec::disable);

//        http.oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));

        // =========================================================================
        // NOTE: http.oauth2Login(Customizer.withDefaults())
        // -------------------------------------------------------------------------
        // By default, Spring Security RESERVES the exact URL path "/login" to render
        // its built-in HTML page ("Login with OAuth 2.0" selection menu).
        //
        // Behavior Comparison:
        // 1. /dashboard or /customers:
        //    - NOT reserved by Spring.
        //    - Matches .anyExchange().authenticated().
        //    - Spring sees an unauthenticated request to a protected page, so it
        //      IMMEDIATELY redirects the browser to the Identity Server on :9090.
        //
        // 2. /login:
        //    - RESERVED by Spring Security default OAuth2 configuration.
        //    - Instead of redirecting to :9090, Spring stops and displays its own
        //      internal login provider selection page.
        //
        // To skip Spring's /login menu and redirect directly to :9090 from frontend:
        //    Link directly to: /oauth2/authorization/itp-adminbff
        // =========================================================================
        http.oauth2Login(Customizer.withDefaults());

        return http.build();
    }
}
