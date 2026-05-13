package com.yokaiworks.kon_backend.auth.service;

import com.yokaiworks.kon_backend.auth.model.entity.RefreshToken;
import com.yokaiworks.kon_backend.auth.model.entity.User;
import com.yokaiworks.kon_backend.auth.repository.RefreshTokenRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.Optional;

/**
 * JWT access token ve refresh token yönetimi.
 *
 * Access Token  — JWT, 15 dakika, stateless
 * Refresh Token — opaque (rastgele string), 30 gün, DB'de hash olarak saklanır
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.access-token-expiry-minutes:15}")
    private int accessTokenExpiryMinutes;

    @Value("${jwt.refresh-token-expiry-days:30}")
    private int refreshTokenExpiryDays;

    // -------------------------------------------------------------------------
    // Access Token (JWT)
    // -------------------------------------------------------------------------

    /**
     * Kullanıcı için JWT access token üretir.
     * Token içinde: userId, username, role
     */
    public String generateAccessToken(User user) {
        Date now    = new Date();
        Date expiry = new Date(now.getTime() + (long) accessTokenExpiryMinutes * 60 * 1000);

        return Jwts.builder()
                .subject(String.valueOf(user.id()))
                .claim("username", user.username())
                .claim("role", user.role().name())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * JWT token'ı doğrular ve claims döner.
     * Geçersiz veya süresi dolmuşsa empty döner.
     */
    public Optional<Claims> validateAccessToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(claims);
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Invalid JWT token: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Claims'ten userId çıkarır.
     */
    public Long getUserIdFromClaims(Claims claims) {
        return Long.parseLong(claims.getSubject());
    }

    // -------------------------------------------------------------------------
    // Refresh Token
    // -------------------------------------------------------------------------

    /**
     * Yeni bir refresh token üretir ve DB'ye kaydeder.
     * Token'ın kendisi kullanıcıya verilir, DB'de sadece hash'i saklanır.
     */
    public String generateRefreshToken(User user, String deviceInfo, String ipAddress) {
        // Güvenli rastgele token üret
        String rawToken = generateSecureToken();
        String tokenHash = hashToken(rawToken);

        OffsetDateTime expiresAt = OffsetDateTime.now()
                .plusDays(refreshTokenExpiryDays);

        refreshTokenRepository.save(user.id(), tokenHash, deviceInfo, ipAddress, expiresAt);

        return rawToken;
    }

    /**
     * Refresh token'ı doğrular.
     * Geçerli, süresi dolmamış ve revoke edilmemiş olmalı.
     */
    public Optional<RefreshToken> validateRefreshToken(String rawToken) {
        String tokenHash = hashToken(rawToken);
        return refreshTokenRepository.findByTokenHash(tokenHash)
                .filter(RefreshToken::isValid);
    }

    /**
     * Refresh token'ı iptal eder (logout).
     */
    public void revokeRefreshToken(String rawToken) {
        String tokenHash = hashToken(rawToken);
        refreshTokenRepository.findByTokenHash(tokenHash)
                .ifPresent(token -> refreshTokenRepository.revoke(token.id()));
    }

    /**
     * Kullanıcının tüm refresh tokenlarını iptal eder.
     * Şifre değişikliği veya "tüm cihazlardan çıkış" için.
     */
    public void revokeAllTokensForUser(Long userId) {
        refreshTokenRepository.revokeAllByUserId(userId);
    }

    /**
     * Refresh token'ın son kullanım zamanını günceller.
     */
    public void updateLastUsed(RefreshToken token) {
        refreshTokenRepository.updateLastUsed(token.id());
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private SecretKey getSigningKey() {
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[48]; // 384 bit
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}