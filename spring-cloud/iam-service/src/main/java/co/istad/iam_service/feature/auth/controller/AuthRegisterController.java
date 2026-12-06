package co.istad.iam_service.feature.auth.controller;

import co.istad.iam_service.domain.Role;
import co.istad.iam_service.domain.User;
import co.istad.iam_service.feature.role.RoleRepository;
import co.istad.iam_service.feature.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthRegisterController {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public record RegisterRequest(
            String username,
            String email,
            String firstName,
            String lastName,
            String password
    ) {}

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        if (request == null || request.username() == null || request.username().trim().length() < 3) {
            return ResponseEntity.badRequest().body(Map.of("message", "Username must be at least 3 characters."));
        }
        if (request.email() == null || !request.email().contains("@")) {
            return ResponseEntity.badRequest().body(Map.of("message", "Valid email is required."));
        }
        if (request.password() == null || request.password().length() < 6) {
            return ResponseEntity.badRequest().body(Map.of("message", "Password must be at least 6 characters."));
        }

        String cleanUsername = request.username().trim();
        String cleanEmail = request.email().trim().toLowerCase();

        if (userRepository.findByUsername(cleanUsername).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Username already exists."));
        }
        if (userRepository.findByEmail(cleanEmail).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Email already exists."));
        }

        User user = new User();
        user.setUuid(UUID.randomUUID().toString());
        user.setUsername(cleanUsername);
        user.setEmail(cleanEmail);
        user.setGivenName(request.firstName() != null && !request.firstName().isBlank() ? request.firstName().trim() : cleanUsername);
        user.setFamilyName(request.lastName() != null ? request.lastName().trim() : "");
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setAccountNonExpired(true);
        user.setAccountNonLocked(true);
        user.setCredentialsNonExpired(true);
        user.setIsEnabled(true);

        Set<Role> defaultRoles = new HashSet<>();
        Role ownerRole = roleRepository.findByName("OWNER");
        if (ownerRole != null) defaultRoles.add(ownerRole);
        Role userRole = roleRepository.findByName("USER");
        if (userRole != null) defaultRoles.add(userRole);
        user.setRoles(defaultRoles);

        User saved = userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "uuid", saved.getUuid(),
                "username", saved.getUsername(),
                "email", saved.getEmail(),
                "roles", saved.getRoles().stream().map(Role::getName).toList(),
                "message", "Account registered successfully with default OWNER role."
        ));
    }
}
