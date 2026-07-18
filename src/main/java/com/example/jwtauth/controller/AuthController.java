package com.example.jwtauth.controller;

import com.example.jwtauth.dto.AuthDtos.*;
import com.example.jwtauth.entity.User;
import com.example.jwtauth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * POST /api/auth/signup
     * Creates a new user and returns access + refresh tokens (auto-login on signup).
     */
    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.signup(request));
    }

    /**
     * POST /api/auth/login
     * Login with email + password only. Returns access + refresh tokens.
     * Each login = a new device session; other devices stay logged in.
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    /**
     * POST /api/auth/refresh
     * When the access token expires, call this with the refresh token
     * to get a new access token (refresh token is rotated too).
     */
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    /**
     * POST /api/auth/logout
     * Logout from THIS device only - send the device's refresh token in the body.
     * Other devices remain logged in.
     */
    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request);
        return ResponseEntity.ok(Map.of("message", "Logged out from this device"));
    }

    /**
     * POST /api/auth/logout-all (protected - send Bearer access token)
     * Logout from ALL devices - revokes every session of the user.
     */
    @PostMapping("/logout-all")
    public ResponseEntity<Map<String, String>> logoutAll(@AuthenticationPrincipal User user) {
        authService.logoutAllDevices(user);
        return ResponseEntity.ok(Map.of("message", "Logged out from all devices"));
    }
}
