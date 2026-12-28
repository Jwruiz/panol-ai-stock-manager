package com.panol.demo.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    private final String operatorUsername;
    private final String operatorPassword;
    private final String viewerUsername;
    private final String viewerPassword;

    public AuthController(
            JwtService jwtService,
            PasswordEncoder passwordEncoder,
            @Value("${app.security.users.operator.username:}") String operatorUsername,
            @Value("${app.security.users.operator.password:}") String operatorPassword,
            @Value("${app.security.users.viewer.username:}") String viewerUsername,
            @Value("${app.security.users.viewer.password:}") String viewerPassword) {
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.operatorUsername = operatorUsername;
        this.operatorPassword = operatorPassword;
        this.viewerUsername = viewerUsername;
        this.viewerPassword = viewerPassword;
    }

    public record LoginRequest(
            String username,
            String password
    ) {}

    public record LoginResponse(
            String token,
            String tokenType,
            String username,
            String role
    ) {}

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        if (request == null
                || request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Debes enviar usuario y contraseña"));
        }

        String inputUser = request.username().trim();
        String inputPass = request.password();

        Role matchedRole = resolveRole(inputUser, inputPass);
        if (matchedRole == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Credenciales inválidas"));
        }

        String token = jwtService.generateToken(inputUser, matchedRole);
        return ResponseEntity.ok(new LoginResponse(
                token,
                "Bearer",
                inputUser,
                matchedRole.name()
        ));
    }

    private Role resolveRole(String username, String rawPassword) {
        if (!operatorUsername.isBlank()
                && operatorUsername.equals(username)
                && matchesPassword(rawPassword, operatorPassword)) {
            return Role.OPERATOR;
        }

        if (!viewerUsername.isBlank()
                && viewerUsername.equals(username)
                && matchesPassword(rawPassword, viewerPassword)) {
            return Role.VIEWER;
        }

        return null;
    }

    private boolean matchesPassword(String rawPassword, String configuredPassword) {
        if (configuredPassword == null || configuredPassword.isBlank()) {
            return false;
        }
        // Si el valor configurado es un hash BCrypt ($2a$, $2b$, $2y$), valida con PasswordEncoder
        if (configuredPassword.startsWith("$2a$")
                || configuredPassword.startsWith("$2b$")
                || configuredPassword.startsWith("$2y$")) {
            return passwordEncoder.matches(rawPassword, configuredPassword);
        }
        // En desarrollo local permite contraseña directa configurada en properties/entorno
        return configuredPassword.equals(rawPassword);
    }
}