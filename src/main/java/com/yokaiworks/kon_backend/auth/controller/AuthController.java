package com.yokaiworks.kon_backend.auth.controller;

import com.yokaiworks.kon_backend.auth.model.dto.AuthDtos.*;
import com.yokaiworks.kon_backend.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Auth endpoint'leri:
 *
 * POST /api/auth/register  — kayıt
 * POST /api/auth/login     — giriş
 * POST /api/auth/refresh   — access token yenile
 * POST /api/auth/logout    — çıkış (mevcut cihaz)
 * POST /api/auth/logout-all — tüm cihazlardan çıkış
 * GET  /api/auth/me        — mevcut kullanıcı bilgisi
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthResponse response = authService.register(
                request,
                getDeviceInfo(httpRequest),
                getIpAddress(httpRequest)
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthResponse response = authService.login(
                request,
                getDeviceInfo(httpRequest),
                getIpAddress(httpRequest)
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @Valid @RequestBody RefreshRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthResponse response = authService.refresh(
                request,
                getDeviceInfo(httpRequest),
                getIpAddress(httpRequest)
        );
        return ResponseEntity.ok(response);
    }

    /**
     * Mevcut cihazdan çıkış.
     * JWT (Authorization header) + refresh token (body) ikisi de gerekli.
     * Refresh token'ın JWT'deki kullanıcıya ait olduğu doğrulanır.
     */
    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(
            @Valid @RequestBody RefreshRequest request,
            @AuthenticationPrincipal Long userId
    ) {
        authService.logout(request.refreshToken(), userId);
        return ResponseEntity.ok(new MessageResponse("Çıkış yapıldı"));
    }

    /**
     * Tüm cihazlardan çıkış.
     * Sadece JWT (Authorization header) yeterli.
     */
    @PostMapping("/logout-all")
    public ResponseEntity<MessageResponse> logoutAll(
            @AuthenticationPrincipal Long userId
    ) {
        authService.logoutAll(userId);
        return ResponseEntity.ok(new MessageResponse("Tüm cihazlardan çıkış yapıldı"));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(
            @AuthenticationPrincipal Long userId
    ) {
        // UserRepository'den çekip döneceğiz — AuthService üzerinden
        // userId zaten filter tarafından set edildi
        return ResponseEntity.ok(authService.getCurrentUser(userId));
    }

    @PostMapping("/extension-session")
    public ResponseEntity<AuthResponse> createExtensionSession(
            @AuthenticationPrincipal Long userId,
            HttpServletRequest httpRequest
    ) {
        AuthResponse response = authService.createExtensionSession(
                userId,
                getIpAddress(httpRequest)
        );
        return ResponseEntity.ok(response);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private String getDeviceInfo(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        return userAgent != null ? userAgent.substring(0, Math.min(userAgent.length(), 200)) : "Unknown";
    }

    private String getIpAddress(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}