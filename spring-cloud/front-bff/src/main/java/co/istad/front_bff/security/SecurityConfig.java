package co.istad.dara.ebanking.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.client.oidc.web.server.logout.OidcClientInitiatedServerLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.logout.RedirectServerLogoutSuccessHandler;
import org.springframework.security.web.server.authentication.logout.ServerLogoutSuccessHandler;

import java.net.URI;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

//    ReactiveClientRegistrationRepository clientRegistrationRepository : is the bean that automatically created when we configure Client in application.yaml
    @Bean
    public SecurityWebFilterChain webSecurity(ServerHttpSecurity http,
                                              ReactiveClientRegistrationRepository clientRegistrationRepository) {


        http.authorizeExchange(exchange -> exchange
                .pathMatchers("/accounts/**", "/auth/**", "/profile").authenticated()
                .anyExchange().permitAll()
        );

        http.csrf(ServerHttpSecurity.CsrfSpec::disable);
        http.formLogin(ServerHttpSecurity.FormLoginSpec::disable);
        //http.logout(ServerHttpSecurity.LogoutSpec::disable);
        http.httpBasic(ServerHttpSecurity.HttpBasicSpec::disable);

        http.oauth2Login(Customizer.withDefaults());

        // customize logout
        http.logout(logoutSpec -> logoutSpec
                .logoutSuccessHandler(oidcLogoutSuccessHandler(clientRegistrationRepository))
        );

        return http.build();
    }


    /* OIDC logout
     we use OIDC logout when we want to break all session we have after we logouted
     When you use OIDC Logout:

     * Client / BFF Session is destroyed:
            The session cookie on your admin-bff or front-bff (:9991 / :9990) is deleted.
            The cached access_token and refresh_token are wiped out.

      * IAM / Identity Server Session is destroyed:
            The BFF redirects to the Identity Server (http://localhost:9090/connect/logout).
            The IAM server invalidates its JSESSIONID cookie and revokes the user's active login.

       * All other Connected Apps (SSO) are logged out:
            If the user was also logged into another portal (like a Customer App or Admin Portal sharing the same IAM), they are logged out of EVERYTHING.
    */
    private ServerLogoutSuccessHandler oidcLogoutSuccessHandler(ReactiveClientRegistrationRepository clientRegistrationRepository) {
        OidcClientInitiatedServerLogoutSuccessHandler oidcLogoutSuccessHandler =
                new OidcClientInitiatedServerLogoutSuccessHandler(clientRegistrationRepository);
        oidcLogoutSuccessHandler.setPostLogoutRedirectUri("{baseUrl}");

        return oidcLogoutSuccessHandler;
    }

    /* Client logout
     * we use "http.logout(Customizer.withDefaults()); // or custom ServerLogoutSuccessHandle"
           - when we want to break only client session (frontBFF) we have after we logouted but for resource server (iam server) stay having session
     * What gets destroyed:
            The SESSION cookie on port 9990 or 9991 (BFF) is invalidated.
            The cached access_token and refresh_token stored on the BFF are deleted.
      * What stays alive:
            The JSESSIONID cookie on the Identity Server (:9090) is STILL ALIVE!
       * The Result:
            The user is logged out of the frontend app.
            BUT if the user clicks "Sign In" again, the browser hits :9090, detects the existing session on :9090, and logs them back in immediately WITHOUT asking for username/password again! (Single Sign-On convenience).
     */
    private ServerLogoutSuccessHandler serverLogoutSuccessHandler() {

        RedirectServerLogoutSuccessHandler redirectServerLogoutSuccessHandler =
                new RedirectServerLogoutSuccessHandler();

        final String DEFAULT_LOGOUT_SUCCESS_URL = "/";

        URI logoutSuccessUrl = URI.create(DEFAULT_LOGOUT_SUCCESS_URL);

        redirectServerLogoutSuccessHandler.setLogoutSuccessUrl(logoutSuccessUrl);

        return redirectServerLogoutSuccessHandler;
    }


}