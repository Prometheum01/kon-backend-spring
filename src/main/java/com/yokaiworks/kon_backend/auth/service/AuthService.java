package com.yokaiworks.kon_backend.auth.service;

import com.yokaiworks.kon_backend.auth.model.dto.AuthDtos.*;
import com.yokaiworks.kon_backend.auth.model.entity.RefreshToken;
import com.yokaiworks.kon_backend.auth.model.entity.User;
import com.yokaiworks.kon_backend.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Kayıt, giriş, çıkış, token yenileme işlemleri.
 *
 * AuthService iş mantığını yönetir:
 * - Validasyon (username/email müsait mi?)
 * - Şifre hash'leme
 * - Token üretimi TokenService'e delege edilir
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository    userRepository;
    private final TokenService      tokenService;
    private final PasswordEncoder   passwordEncoder;

    /**
     * Yeni kullanıcı kaydı.
     *
     * @throws AuthException username veya email zaten varsa
     */
    public AuthResponse register(RegisterRequest request, String deviceInfo, String ipAddress) {
        // Username ve email müsait mi?
        if (userRepository.existsByUsername(request.username())) {
            throw new AuthException("Bu username zaten kullanımda");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new AuthException("Bu e-posta adresi zaten kayıtlı");
        }

        // Şifreyi hashle ve kaydet
        String passwordHash = passwordEncoder.encode(request.password());
        User user = userRepository.save(request.username(), request.email(), passwordHash);

        log.info("New user registered: {} ({})", user.username(), user.email());

        return buildAuthResponse(user, deviceInfo, ipAddress);
    }

    /**
     * Giriş — username veya email + şifre.
     *
     * @throws AuthException kimlik bilgileri yanlışsa
     */
    public AuthResponse login(LoginRequest request, String deviceInfo, String ipAddress) {
        User user = userRepository.findByUsernameOrEmail(request.identifier())
                .orElseThrow(() -> new AuthException("Kullanıcı adı veya şifre hatalı"));

        if (!user.isActive()) {
            throw new AuthException("Hesabınız devre dışı bırakılmış");
        }

        if (!passwordEncoder.matches(request.password(), user.passwordHash())) {
            throw new AuthException("Kullanıcı adı veya şifre hatalı");
        }

        log.info("User logged in: {}", user.username());

        return buildAuthResponse(user, deviceInfo, ipAddress);
    }

    /**
     * Access token'ı refresh token ile yeniler.
     * Eski refresh token iptal edilir, yenisi üretilir (token rotation).
     *
     * @throws AuthException refresh token geçersizse
     */
    public AuthResponse refresh(RefreshRequest request, String fallbackDeviceInfo, String ipAddress) {
        RefreshToken oldToken = tokenService
                .validateRefreshToken(request.refreshToken())
                .orElseThrow(() -> new AuthException("Geçersiz veya süresi dolmuş token"));

        User user = userRepository.findById(oldToken.userId())
                .orElseThrow(() -> new AuthException("Kullanıcı bulunamadı"));

        if (!user.isActive()) {
            throw new AuthException("Hesabınız devre dışı bırakılmış");
        }

        // 1. Eski token'ın cihaz bilgisini koru (Extension ise extension kalsın!)
        String preservedDeviceInfo = (oldToken.deviceInfo() != null && !oldToken.deviceInfo().isBlank())
                ? oldToken.deviceInfo()
                : fallbackDeviceInfo;

        // 2. Eski token'ı iptal et (Rotation)
        tokenService.revokeRefreshToken(request.refreshToken());

        // 3. Orijinal cihaz bilgisiyle yeni token üret
        String accessToken  = tokenService.generateAccessToken(user);
        String refreshToken = tokenService.generateRefreshToken(user, preservedDeviceInfo, ipAddress);

        return new AuthResponse(
                accessToken,
                refreshToken,
                toUserResponse(user)
        );
    }

    /**
     * Çıkış — refresh token'ı iptal eder.
     * Refresh token'ın sahibi JWT'deki userId ile eşleşmeli.
     */
    public void logout(String rawRefreshToken, Long requestingUserId) {
        RefreshToken token = tokenService.validateRefreshToken(rawRefreshToken)
                .orElseThrow(() -> new AuthException("Geçersiz veya süresi dolmuş token"));

        if (!token.userId().equals(requestingUserId)) {
            throw new AuthException("Bu token size ait değil");
        }

        tokenService.revokeRefreshToken(rawRefreshToken);
    }

    /**
     * Tüm cihazlardan çıkış.
     * Refresh token'ın sahibi JWT'deki userId ile eşleşmeli.
     */
    public void logoutAll(Long userId) {
        tokenService.revokeAllTokensForUser(userId);
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private AuthResponse buildAuthResponse(User user, String deviceInfo, String ipAddress) {
        String accessToken  = tokenService.generateAccessToken(user);
        String refreshToken = tokenService.generateRefreshToken(user, deviceInfo, ipAddress);

        return new AuthResponse(
                accessToken,
                refreshToken,
                toUserResponse(user)
        );
    }

    public AuthResponse createExtensionSession(Long userId, String ipAddress) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthException("Kullanıcı bulunamadı"));

        if (!user.isActive()) {
            throw new AuthException("Hesabınız devre dışı bırakılmış");
        }

        return buildAuthResponse(user, "KON Chrome Extension", ipAddress);
    }

    public UserResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthException("Kullanıcı bulunamadı"));
        return toUserResponse(user);
    }

    public UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.id(),
                user.username(),
                user.email(),
                user.role().name(),
                user.isEmailVerified()
        );
    }

    // -------------------------------------------------------------------------
    // Exception
    // -------------------------------------------------------------------------

    public static class AuthException extends RuntimeException {
        public AuthException(String message) {
            super(message);
        }
    }
}