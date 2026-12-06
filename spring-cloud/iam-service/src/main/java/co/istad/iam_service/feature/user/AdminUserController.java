package co.istad.iam_service.feature.user;

import co.istad.iam_service.domain.Role;
import co.istad.iam_service.domain.User;
import co.istad.iam_service.feature.role.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public record CreateAdminUserRequest(
            String username,
            String email,
            String firstName,
            String lastName,
            String password
    ) {}

    public record UpdateAdminUserRequest(
            String username,
            String email,
            String firstName,
            String lastName
    ) {}

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> listUsers() {
        List<Map<String, Object>> users = userRepository.findAll().stream()
                .map(this::toAdminUserDto)
                .toList();
        return ResponseEntity.ok(users);
    }

    @PostMapping
    public ResponseEntity<?> createUser(@RequestBody CreateAdminUserRequest request) {
        if (request == null || request.username() == null || request.username().isBlank()
                || request.email() == null || request.email().isBlank()
                || request.password() == null || request.password().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "username, email, and password are required."));
        }
        if (userRepository.findByUsername(request.username().trim()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Username already exists."));
        }
        if (userRepository.findByEmail(request.email().trim()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Email already exists."));
        }

        User user = new User();
        user.setUuid(UUID.randomUUID().toString());
        user.setUsername(request.username().trim());
        user.setEmail(request.email().trim());
        user.setGivenName(request.firstName() != null && !request.firstName().isBlank() ? request.firstName().trim() : request.username().trim());
        user.setFamilyName(request.lastName() != null ? request.lastName().trim() : "");
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setAccountNonExpired(true);
        user.setAccountNonLocked(true);
        user.setCredentialsNonExpired(true);
        user.setIsEnabled(true);

        Role userRole = roleRepository.findByName("USER");
        if (userRole != null) {
            user.setRoles(new HashSet<>(Set.of(userRole)));
        }
        User saved = userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(toAdminUserDto(saved));
    }

    @PatchMapping("/{userId}")
    public ResponseEntity<?> updateUser(@PathVariable String userId, @RequestBody UpdateAdminUserRequest request) {
        Optional<User> userOpt = findUserByIdOrUuid(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        User user = userOpt.get();
        if (request.username() != null && !request.username().isBlank()) {
            user.setUsername(request.username().trim());
        }
        if (request.email() != null && !request.email().isBlank()) {
            user.setEmail(request.email().trim());
        }
        if (request.firstName() != null) {
            user.setGivenName(request.firstName().trim());
        }
        if (request.lastName() != null) {
            user.setFamilyName(request.lastName().trim());
        }
        User saved = userRepository.save(user);
        return ResponseEntity.ok(toAdminUserDto(saved));
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<?> disableUser(@PathVariable String userId) {
        Optional<User> userOpt = findUserByIdOrUuid(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        User user = userOpt.get();
        user.setIsEnabled(false);
        User saved = userRepository.save(user);
        return ResponseEntity.ok(toAdminUserDto(saved));
    }

    @PostMapping("/{userId}/reactivate")
    public ResponseEntity<?> reactivateUser(@PathVariable String userId) {
        Optional<User> userOpt = findUserByIdOrUuid(userId);
        if (userOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        User user = userOpt.get();
        user.setIsEnabled(true);
        user.setAccountNonLocked(true);
        User saved = userRepository.save(user);
        return ResponseEntity.ok(toAdminUserDto(saved));
    }

    private Optional<User> findUserByIdOrUuid(String userId) {
        Optional<User> byUuid = userRepository.findByUuid(userId);
        if (byUuid.isPresent()) {
            return byUuid;
        }
        try {
            return userRepository.findById(Long.parseLong(userId));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    private Map<String, Object> toAdminUserDto(User u) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", u.getUuid() != null ? u.getUuid() : String.valueOf(u.getId()));
        map.put("oauthId", u.getUuid());
        map.put("username", u.getUsername());
        map.put("email", u.getEmail());
        map.put("firstName", u.getGivenName());
        map.put("lastName", u.getFamilyName());
        map.put("deleted", !Boolean.TRUE.equals(u.getIsEnabled()));
        map.put("roles", u.getRoles() != null ? u.getRoles().stream().map(Role::getName).toList() : List.of());
        map.put("createdAt", u.getCreatedDate() != null ? u.getCreatedDate().toString() : null);
        map.put("updatedAt", u.getLastModifiedDate() != null ? u.getLastModifiedDate().toString() : null);
        return map;
    }
}
