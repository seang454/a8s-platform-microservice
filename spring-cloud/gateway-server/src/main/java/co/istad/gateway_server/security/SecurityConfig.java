package co.istad.dara.itp_gateway.security;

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

        // we set security in this gateway  (.authenticated()) so we will have both security in gateway and IAM
        http.authorizeExchange(exchange -> exchange
                .pathMatchers("/actuator/health", "/actuator/info").permitAll()
                .anyExchange().authenticated()
        );

        // we enable csrf when want to do with NextJs token when do put patch post
        http.csrf(ServerHttpSecurity.CsrfSpec::disable);
        http.formLogin(ServerHttpSecurity.FormLoginSpec::disable);
        http.httpBasic(ServerHttpSecurity.HttpBasicSpec::disable);
        http.logout(ServerHttpSecurity.LogoutSpec::disable);

        /*
         1. RESOURCE SERVER: Validates incoming Bearer JWT tokens against the IAM issuer key
         This ensures unauthenticated requests cannot proceed through the gateway.
        If Postman or your Next.js frontend calls the API with a Bearer Token →Handled by oauth2ResourceServer(...) (validates JWT and forwards).
        mean if you want to request by postman cuz postgres do not store session like set this (http.oauth2Login(Customizer.withDefaults());)
         */

        http.oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));

        /* 2. OAUTH2 CLIENT / LOGIN (Optional / When enabled):
         If enabled, unauthorized users hitting browser routes are redirected to IAM login page.
         If a human types the URL in a browser without a token: → Handled by oauth2Login(...) (redirects smoothly to the IAM login page so they can log in).
        */
        http.oauth2Login(Customizer.withDefaults());

        return http.build();
    }
}
