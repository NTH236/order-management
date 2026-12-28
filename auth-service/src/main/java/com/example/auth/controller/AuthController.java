package com.example.auth.controller;

import com.example.auth.config.JwtUtil;
import com.example.auth.dto.*;
import com.example.auth.entity.User;
import com.example.auth.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@RestController
@RequestMapping({"/api/auth", "/auth"})
@Tag(name = "Authentication", description = "Endpoints for login, register and token validation (TH2-TH6 unified)")
public class AuthController {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public AuthController(JwtUtil jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    @PostMapping("/login")
    @Operation(summary = "Login and generate JWT token (supports plain, Base64 or MD5 password)")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        Optional<User> userOpt = userRepository.findByUsername(request.getUsername());

        if (userOpt.isEmpty() || !matchesPassword(userOpt.get().getPassword(), request.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Invalid username or password"));
        }

        User user = userOpt.get();
        List<String> roles = parseRoles(user.getRole());
        String token = jwtUtil.generateToken(user.getUsername(), roles);

        user.setToken(token);
        userRepository.save(user);

        AuthResponse response = AuthResponse.builder()
                .token(token)
                .type("Bearer")
                .username(user.getUsername())
                .roles(roles)
                .expiresInMs(jwtUtil.getExpirationMs())
                .build();

        return ResponseEntity.ok(ApiResponse.success(response, "Login successful"));
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new user in auth_db")
    public ResponseEntity<ApiResponse<Map<String, Object>>> register(@Valid @RequestBody RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error(409, "Username already exists"));
        }

        User saved = userRepository.save(User.builder()
                .username(request.getUsername().trim())
                .password(request.getPassword())
                .email(request.getEmail())
                .role("ROLE_USER")
                .build());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", saved.getId());
        data.put("username", saved.getUsername());
        data.put("email", saved.getEmail());
        data.put("roles", parseRoles(saved.getRole()));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(data, "User registered successfully"));
    }

    @GetMapping({"", "/validate"})
    @Operation(summary = "Validate JWT Bearer Token (GET /api/auth/validate or /auth)")
    public ResponseEntity<ApiResponse<TokenValidationResponse>> validateToken(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(value = "token", required = false) String paramToken) {
        return doValidate(authHeader, paramToken);
    }

    @PostMapping({"", "/validate"})
    @Operation(summary = "Validate JWT Bearer Token (POST /api/auth/validate or /auth)")
    public ResponseEntity<ApiResponse<TokenValidationResponse>> validateTokenPost(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody(required = false) Map<String, Object> body) {
        String bodyToken = (body != null && body.get("token") != null) ? body.get("token").toString() : null;
        return doValidate(authHeader, bodyToken);
    }

    @GetMapping("/me")
    @Operation(summary = "Get current user info from Bearer token")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCurrentUser(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Missing or invalid Authorization header"));
        }

        String token = authHeader.substring(7).trim();
        if (!jwtUtil.isTokenValid(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Token is expired or invalid"));
        }

        String username = jwtUtil.getUsernameFromToken(token);
        List<String> roles = jwtUtil.getRolesFromToken(token);

        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "username", username,
                "roles", roles
        ), "User details retrieved successfully"));
    }

    @GetMapping("/health")
    @Operation(summary = "Service Health Check")
    public ResponseEntity<ApiResponse<Map<String, String>>> health() {
        return ResponseEntity.ok(ApiResponse.success(
                Map.of("status", "UP", "service", "auth-service", "port", "8081"),
                "Auth service is running"
        ));
    }

    private ResponseEntity<ApiResponse<TokenValidationResponse>> doValidate(String authHeader, String fallbackToken) {
        String token = null;
        if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7).trim();
        } else if (StringUtils.hasText(fallbackToken)) {
            token = fallbackToken.trim();
        }

        if (!StringUtils.hasText(token) || !jwtUtil.isTokenValid(token)) {
            TokenValidationResponse invalidResponse = TokenValidationResponse.builder()
                    .valid(false)
                    .message("Token is invalid, missing, or expired")
                    .build();
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Token verification failed", invalidResponse));
        }

        String username = jwtUtil.getUsernameFromToken(token);
        List<String> roles = jwtUtil.getRolesFromToken(token);

        TokenValidationResponse validationResponse = TokenValidationResponse.builder()
                .valid(true)
                .username(username)
                .roles(roles)
                .message("Token is valid")
                .build();

        return ResponseEntity.ok(ApiResponse.success(validationResponse, "Token validated successfully"));
    }

    private List<String> parseRoles(String roleField) {
        if (!StringUtils.hasText(roleField)) {
            return List.of("ROLE_USER");
        }
        return Arrays.stream(roleField.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(r -> r.startsWith("ROLE_") ? r : "ROLE_" + r)
                .toList();
    }

    private boolean matchesPassword(String storedPlain, String provided) {
        if (storedPlain.equals(provided)) {
            return true;
        }
        String base64 = Base64.getEncoder().encodeToString(storedPlain.getBytes(StandardCharsets.UTF_8));
        if (base64.equals(provided)) {
            return true;
        }
        return md5Hex(storedPlain).equalsIgnoreCase(provided);
    }

    private String md5Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
