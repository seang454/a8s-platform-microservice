package co.istad.iam_service.feature.auth.controller;

import co.istad.iam_service.domain.Role;
import co.istad.iam_service.domain.User;
import co.istad.iam_service.feature.role.RoleRepository;
import co.istad.iam_service.feature.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Controller
@RequiredArgsConstructor
public class LoginController {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String handleRegister(
            @RequestParam("username") String username,
            @RequestParam("email") String email,
            @RequestParam(value = "firstName", defaultValue = "") String firstName,
            @RequestParam(value = "lastName", defaultValue = "") String lastName,
            @RequestParam("password") String password,
            @RequestParam("confirmPassword") String confirmPassword,
            Model model
    ) {
        String cleanUsername = username != null ? username.trim() : "";
        String cleanEmail = email != null ? email.trim().toLowerCase() : "";

        if (cleanUsername.length() < 3) {
            model.addAttribute("error", "Username must be at least 3 characters.");
            return "register";
        }
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            model.addAttribute("error", "Please enter a valid email address.");
            return "register";
        }
        if (password == null || password.length() < 6) {
            model.addAttribute("error", "Password must be at least 6 characters.");
            return "register";
        }
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Passwords do not match.");
            return "register";
        }
        if (userRepository.findByUsername(cleanUsername).isPresent()) {
            model.addAttribute("error", "Username is already taken.");
            return "register";
        }
        if (userRepository.findByEmail(cleanEmail).isPresent()) {
            model.addAttribute("error", "An account with this email already exists.");
            return "register";
        }

        User user = new User();
        user.setUuid(UUID.randomUUID().toString());
        user.setUsername(cleanUsername);
        user.setEmail(cleanEmail);
        user.setGivenName(!firstName.isBlank() ? firstName.trim() : cleanUsername);
        user.setFamilyName(!lastName.isBlank() ? lastName.trim() : "");
        user.setPassword(passwordEncoder.encode(password));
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

        userRepository.save(user);
        return "redirect:/login?registered=true";
    }
}
