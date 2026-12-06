package co.istad.iam_service.feature.user;

import co.istad.iam_service.domain.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final UserRepository userRepository;

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getMyProfile(Authentication authentication) {
        Optional<User> userOpt = resolveUser(authentication);
        if (userOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(toProfileDto(userOpt.get()));
    }

    @PutMapping("/me")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> updateMyProfile(
            Authentication authentication,
            @RequestBody Map<String, Object> payload
    ) {
        Optional<User> userOpt = resolveUser(authentication);
        if (userOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        User user = userOpt.get();
        Object personalObj = payload.get("personal");
        if (personalObj instanceof Map<?, ?> personal) {
            Object fn = personal.get("firstName");
            Object ln = personal.get("lastName");
            Object email = personal.get("email");
            if (fn instanceof String s && !s.isBlank()) user.setGivenName(s.trim());
            if (ln instanceof String s) user.setFamilyName(s.trim());
            if (email instanceof String s && !s.isBlank()) user.setEmail(s.trim());
        }
        User saved = userRepository.save(user);
        return ResponseEntity.ok(toProfileDto(saved));
    }

    private Optional<User> resolveUser(Authentication authentication) {
        if (authentication == null) return Optional.empty();
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            String uuid = jwt.getClaimAsString("uuid");
            if (uuid != null && !uuid.isBlank()) {
                Optional<User> byUuid = userRepository.findByUuid(uuid);
                if (byUuid.isPresent()) return byUuid;
            }
            String username = jwt.getClaimAsString("preferred_username");
            if (username != null && !username.isBlank()) {
                return userRepository.findByUsername(username);
            }
        }
        return userRepository.findByUsername(authentication.getName());
    }

    private Map<String, Object> toProfileDto(User u) {
        String displayName = ((u.getGivenName() != null ? u.getGivenName() : "") + " " +
                (u.getFamilyName() != null ? u.getFamilyName() : "")).trim();
        if (displayName.isBlank()) displayName = u.getUsername();

        Map<String, Object> personal = new LinkedHashMap<>();
        personal.put("firstName", u.getGivenName() != null ? u.getGivenName() : "");
        personal.put("lastName", u.getFamilyName() != null ? u.getFamilyName() : "");
        personal.put("displayName", displayName);
        personal.put("email", u.getEmail() != null ? u.getEmail() : "");
        personal.put("jobTitle", "Platform Administrator");
        personal.put("department", "Engineering");
        personal.put("bio", "");

        Map<String, Object> locale = new LinkedHashMap<>();
        locale.put("city", "Phnom Penh");
        locale.put("country", "Cambodia");
        locale.put("timezone", "Asia/Phnom_Penh");
        locale.put("language", "EN");
        locale.put("dateFormat", "YYYY-MM-DD");

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("userId", u.getUuid() != null ? u.getUuid() : String.valueOf(u.getId()));
        profile.put("hasAvatar", u.getProfileImage() != null && !u.getProfileImage().isBlank());
        profile.put("avatarVersion", null);
        profile.put("createdAt", u.getCreatedDate() != null ? u.getCreatedDate().toString() : null);
        profile.put("linkedProviders", List.of("iam-service"));
        profile.put("personal", personal);
        profile.put("locale", locale);
        return profile;
    }
}
