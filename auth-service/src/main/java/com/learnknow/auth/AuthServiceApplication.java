package com.learnknow.auth;

import com.learnknow.auth.dto.LoginRequest;
import com.learnknow.auth.dto.LoginResponse;
import com.learnknow.auth.dto.RegisterRequest;
import com.learnknow.auth.dto.UserResponse;
import com.learnknow.auth.model.User;
import com.learnknow.auth.repository.UserRepository;
import com.learnknow.auth.service.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@SpringBootApplication
public class AuthServiceApplication {

    private static final Set<String> ALLOWED_ROLES = Set.of("STUDENT", "INSTRUCTOR", "ADMIN");

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }

    public record UpdateUserRequest(
            @NotBlank(message = "Name must not be blank") String name
    ) {}

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @RestController
    @RequestMapping("/api/auth")
    public static class AuthController {
        private final UserRepository userRepository;
        private final PasswordEncoder passwordEncoder;
        private final JwtService jwtService;

        public AuthController(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
            this.userRepository = userRepository;
            this.passwordEncoder = passwordEncoder;
            this.jwtService = jwtService;
        }

        @PostMapping("/register")
        @ResponseStatus(HttpStatus.CREATED)
        @Transactional
        public UserResponse register(@Valid @RequestBody RegisterRequest request) {
            String normalizedEmail = request.email().trim().toLowerCase();
            if (userRepository.existsByEmail(normalizedEmail)) {
                throw new IllegalArgumentException("Email is already registered");
            }
            String role = (request.role() == null || request.role().isBlank())
                    ? "STUDENT"
                    : request.role().trim().toUpperCase();
            if (!ALLOWED_ROLES.contains(role)) {
                throw new IllegalArgumentException("Invalid role '" + role + "'. Allowed roles: STUDENT, INSTRUCTOR, ADMIN");
            }

            User user = new User();
            user.name = request.name().trim();
            user.email = normalizedEmail;
            user.password = passwordEncoder.encode(request.password());
            user.role = role;

            User saved = userRepository.save(user);
            return toResponse(saved);
        }

        @PostMapping("/login")
        @Transactional(readOnly = true)
        public LoginResponse login(@Valid @RequestBody LoginRequest request) {
            String email = request.email().trim().toLowerCase();
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

            if (!passwordEncoder.matches(request.password(), user.password)) {
                throw new BadCredentialsException("Invalid email or password");
            }

            String token = jwtService.generateToken(user.id, user.email, user.role);
            return new LoginResponse(token, "Bearer", toResponse(user));
        }

        @GetMapping("/me")
        @Transactional(readOnly = true)
        public UserResponse me(Authentication authentication) {
            if (authentication == null || authentication.getName() == null) {
                throw new BadCredentialsException("Authentication is required");
            }
            User user = userRepository.findByEmail(authentication.getName().toLowerCase())
                    .orElseThrow(() -> new NoSuchElementException("Authenticated user not found"));
            return toResponse(user);
        }

        @GetMapping("/users")
        @PreAuthorize("hasAnyRole('ADMIN', 'INSTRUCTOR')")
        @Transactional(readOnly = true)
        public List<UserResponse> getAllUsers() {
            return userRepository.findAll().stream()
                    .map(this::toResponse)
                    .toList();
        }

        @GetMapping("/users/{id}")
        @Transactional(readOnly = true)
        public UserResponse getUser(@PathVariable("id") Long id) {
            User user = userRepository.findById(id)
                    .orElseThrow(() -> new NoSuchElementException("User not found with id: " + id));
            return toResponse(user);
        }

        @PutMapping("/users/{id}")
        @Transactional
        public UserResponse updateUser(
                @PathVariable("id") Long id,
                @Valid @RequestBody UpdateUserRequest request,
                Authentication authentication) {
            User user = userRepository.findById(id)
                    .orElseThrow(() -> new NoSuchElementException("User not found with id: " + id));
            boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
            boolean isSelf = authentication != null && user.email.equalsIgnoreCase(authentication.getName());
            if (!isAdmin && !isSelf) {
                throw new AccessDeniedException("You can only update your own profile");
            }
            user.name = request.name().trim();
            return toResponse(userRepository.save(user));
        }

        @DeleteMapping("/users/{id}")
        @PreAuthorize("hasRole('ADMIN')")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Transactional
        public void deleteUser(@PathVariable("id") Long id) {
            User user = userRepository.findById(id)
                    .orElseThrow(() -> new NoSuchElementException("User not found with id: " + id));
            userRepository.delete(user);
        }

        private UserResponse toResponse(User user) {
            return new UserResponse(user.id, user.name, user.email, user.role, user.createdAt);
        }
    }
}
