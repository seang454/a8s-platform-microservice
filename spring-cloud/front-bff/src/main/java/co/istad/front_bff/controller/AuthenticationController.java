package co.istad.dara.ebanking.controller;

import co.istad.dara.ebanking.dto.AuthenticationResponse;
import co.istad.dara.ebanking.dto.ProfileResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@Slf4j
@RestController
@RequestMapping("/auth")
public class AuthenticationController {

    @GetMapping("/me")
    public Mono<ProfileResponse> me(@AuthenticationPrincipal OidcUser principal) {
        if (principal == null) {
            log.warn("Principal is null in /me endpoint");
            return Mono.empty();
        }
        System.out.println("principle: "+principal);

        return Mono.just(ProfileResponse.builder()
                .uuid(principal.getAttribute("uuid"))
                .username(principal.getPreferredUsername() != null ? principal.getPreferredUsername() : principal.getName())
                .email(principal.getEmail())
                .fullName(principal.getFullName())
                .familyName(principal.getFamilyName())
                .givenName(principal.getGivenName())
                .phoneNumber(principal.getAttribute("phone_number"))
                .profileImage(principal.getAttribute("profile_image"))
                .gender(principal.getAttribute("gender"))
                .authorities(principal.getAttribute("authorities"))
                .build());
    }


    /*
    Authentication object gets its data from: The SESSION Cookie sent by the browser ➡️ looked up in the Spring Session Repository / ReactiveSecurityContextRepository.
         1. Browser (React/Next.js)
           └── Sends Request: GET /auth/is-authenticated
           └── Header includes Cookie: SESSION=a8cac9dd-791e-...
                    │
                    ▼
        2. Spring WebFlux Security Filters (in front-bff / admin-bff)
           └── SecurityContextServerWebExchangeWebFilter extracts the SESSION id.
           └── WebSessionServerSecurityContextRepository retrieves the SecurityContext from memory.
                    │
                    ▼
        3. Spring Security Context (ReactiveSecurityContextHolder)
           └── SecurityContext holds: Authentication (OAuth2AuthenticationToken)
               ├── Principal (DefaultOAuth2User / OidcUser: sub, email, name, roles)
               ├── Credentials (JWT access_token / id_token)
               └── Authorities (ROLE_ADMIN, SCOPE_openid, etc.)
                    │
                    ▼
        4. Your Controller Method Argument
           @GetMapping("/is-authenticated")
           public Mono<AuthenticationResponse> isAuthenticated(Authentication authentication)
           └── Spring automatically injects the SecurityContext's Authentication into this parameter!
    * */
    @GetMapping("/is-authenticated")
    public Mono<AuthenticationResponse> isAuthenticated(Authentication authentication) {
        return Mono.just(AuthenticationResponse.builder()
                .isAuthenticated(authentication != null)
                .build());
    }

    @GetMapping("/profile")
    public Mono<ProfileResponse> profile(@AuthenticationPrincipal OidcUser principal) {
        if (principal == null) {
            log.warn("Principal is null in /profile endpoint");
            return Mono.empty();
        }

        return Mono.just(ProfileResponse.builder()
                .uuid(principal.getAttribute("uuid"))
                .username(principal.getPreferredUsername() != null ? principal.getPreferredUsername() : principal.getName())
                .email(principal.getEmail())
                .fullName(principal.getFullName())
                .familyName(principal.getFamilyName())
                .givenName(principal.getGivenName())
                .phoneNumber(principal.getAttribute("phone_number"))
                .profileImage(principal.getAttribute("profile_image"))
                .gender(principal.getAttribute("gender"))
                .authorities(principal.getAttribute("authorities"))
                .build());
    }

}


//Comparison: Authentication vs @AuthenticationPrincipal OidcUser
//Object	                  What it represents	             Analogy
//Authentication	          The entire security envelope       (holds the principal, credentials/tokens, permissions/authorities, client registration id).The Passport with all visas, security stamps, and customs tags.
//@AuthenticationPrincipal    OidcUser	                          The specific person / identity data (name, email, claims, avatar, sub).	The Photo and Personal Information page inside the passport.