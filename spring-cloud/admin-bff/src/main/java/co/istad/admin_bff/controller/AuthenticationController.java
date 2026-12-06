package co.istad.admin_bff.controller;

import co.istad.admin_bff.dto.AuthenticationResponse;
import co.istad.admin_bff.dto.ProfileResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/auth")
public class AuthenticationController {

    @GetMapping("/me")
    public Mono<ProfileResponse> me(@AuthenticationPrincipal OidcUser principal) {
        if (principal == null) {
            log.warn("Principal is null in admin /me endpoint");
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

    @GetMapping("/is-authenticated")
    public Mono<AuthenticationResponse> isAuthenticated(Authentication authentication) {
        return Mono.just(AuthenticationResponse.builder()
                .isAuthenticated(authentication != null && authentication.isAuthenticated())
                .build());
    }

    @GetMapping("/profile")
    public Mono<ProfileResponse> profile(@AuthenticationPrincipal OidcUser principal) {
        return me(principal);
    }

    @GetMapping("/token")
    public Mono<ResponseEntity<Map<String, String>>> token(
            @AuthenticationPrincipal OidcUser principal,
            @RegisteredOAuth2AuthorizedClient("itp-adminbff") OAuth2AuthorizedClient authorizedClient
    ) {
        if (principal == null || authorizedClient == null || authorizedClient.getAccessToken() == null) {
            return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
        }
        String uuid = principal.getAttribute("uuid");
        String userId = uuid != null && !uuid.isBlank() ? uuid : principal.getName();
        return Mono.just(ResponseEntity.ok(Map.of(
                "accessToken", authorizedClient.getAccessToken().getTokenValue(),
                "userId", userId
        )));
    }
}
