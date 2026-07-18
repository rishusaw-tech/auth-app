package com.example.jwtauth.controller;

import com.example.jwtauth.dto.AuthDtos.DeleteAccountRequest;
import com.example.jwtauth.dto.AuthDtos.UserResponse;
import com.example.jwtauth.entity.User;
import com.example.jwtauth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final AuthService authService;

    /**
     * GET /api/user/me
     * Protected endpoint - requires a valid Bearer token.
     * Returns the currently authenticated user's profile.
     */
    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole().name())
        );
    }

    /**
     * DELETE /api/user/me (protected)
     * Close the account permanently. Requires the password in the body
     * as confirmation - a stolen access token alone cannot delete the account.
     * All sessions are revoked and the user row is deleted.
     */
    @DeleteMapping("/me")
    public ResponseEntity<Map<String, String>> closeAccount(@AuthenticationPrincipal User user,
                                                            @Valid @RequestBody DeleteAccountRequest request) {
        authService.closeAccount(user, request);
        return ResponseEntity.ok(Map.of("message", "Account closed permanently"));
    }
}
