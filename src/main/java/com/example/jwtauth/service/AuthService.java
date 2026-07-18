package com.example.jwtauth.service;

import com.example.jwtauth.dto.AuthDtos.*;
import com.example.jwtauth.entity.RefreshToken;
import com.example.jwtauth.entity.User;
import com.example.jwtauth.repository.UserRepository;
import com.example.jwtauth.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final RefreshTokenService refreshTokenService;

    /**
     * Sign up: create the user and immediately return access + refresh tokens
     * so the user is logged in right after registration.
     */
    public AuthResponse signup(SignupRequest request) {
        if (userRepository.existsByEmail(request.email().toLowerCase())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }

        User user = User.builder()
                .fullName(request.fullName())
                .email(request.email().toLowerCase())
                .password(passwordEncoder.encode(request.password()))
                .role(User.Role.USER)
                .build();

        user = userRepository.save(user);

        return buildAuthResponse(user);
    }

    /**
     * Login with email + password only.
     * Each login creates a NEW session (refresh token) - other devices stay logged in.
     */
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.email().toLowerCase(),
                        request.password()
                )
        );

        User user = userRepository.findByEmail(request.email().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        return buildAuthResponse(user);
    }

    /**
     * Refresh flow: exchange a valid refresh token for a new access token.
     * The refresh token is also rotated (old value stops working).
     */
    public AuthResponse refresh(RefreshRequest request) {
        RefreshToken refreshToken = refreshTokenService.verify(request.refreshToken());
        RefreshToken rotated = refreshTokenService.rotate(refreshToken);

        User user = rotated.getUser();
        String accessToken = jwtService.generateToken(user);

        return new AuthResponse(
                accessToken,
                rotated.getToken(),
                "Bearer",
                jwtService.getExpirationMs(),
                toUserResponse(user)
        );
    }

    /**
     * Logout from THIS device only: revoke the given refresh token.
     * Sessions on other devices keep working.
     */
    public void logout(LogoutRequest request) {
        refreshTokenService.revokeToken(request.refreshToken());
    }

    /**
     * Logout from ALL devices: revoke every refresh token of this user.
     * All devices will be forced to login again once their access tokens expire.
     */
    public void logoutAllDevices(User user) {
        refreshTokenService.revokeAllForUser(user);
    }

    /**
     * Close account permanently. Requires password confirmation
     * so a stolen access token alone cannot delete the account.
     */
    @Transactional
    public void closeAccount(User user, DeleteAccountRequest request) {
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Incorrect password");
        }

        refreshTokenService.revokeAllForUser(user); // kill all sessions first (FK constraint)
        userRepository.delete(user);
    }

    private AuthResponse buildAuthResponse(User user) {
        String accessToken = jwtService.generateToken(user);
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user);

        return new AuthResponse(
                accessToken,
                refreshToken.getToken(),
                "Bearer",
                jwtService.getExpirationMs(),
                toUserResponse(user)
        );
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole().name());
    }
}
