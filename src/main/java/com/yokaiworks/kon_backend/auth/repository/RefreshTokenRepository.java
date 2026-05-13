package com.yokaiworks.kon_backend.auth.repository;

import com.yokaiworks.kon_backend.auth.model.entity.RefreshToken;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class RefreshTokenRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<RefreshToken> tokenMapper = (rs, rowNum) -> new RefreshToken(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getString("token_hash"),
            rs.getString("device_info"),
            rs.getString("ip_address"),
            rs.getObject("expires_at", OffsetDateTime.class),
            rs.getObject("created_at", OffsetDateTime.class),
            rs.getObject("last_used_at", OffsetDateTime.class),
            rs.getBoolean("is_revoked")
    );

    public RefreshToken save(Long userId, String tokenHash, String deviceInfo,
                             String ipAddress, OffsetDateTime expiresAt) {
        Long id = jdbc.queryForObject("""
                INSERT INTO refresh_tokens (user_id, token_hash, device_info, ip_address, expires_at)
                VALUES (?, ?, ?, ?::inet, ?)
                RETURNING id
                """,
                Long.class,
                userId, tokenHash, deviceInfo, ipAddress, expiresAt
        );
        return findById(id).orElseThrow();
    }

    public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM refresh_tokens WHERE token_hash = ?",
                    tokenMapper, tokenHash
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    private Optional<RefreshToken> findById(Long id) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM refresh_tokens WHERE id = ?",
                    tokenMapper, id
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    public void updateLastUsed(Long id) {
        jdbc.update("UPDATE refresh_tokens SET last_used_at = NOW() WHERE id = ?", id);
    }

    public void revoke(Long id) {
        jdbc.update("UPDATE refresh_tokens SET is_revoked = true WHERE id = ?", id);
    }

    /**
     * Kullanıcının tüm aktif tokenlarını iptal et.
     * Şifre değişikliği veya "tüm cihazlardan çıkış" için.
     */
    public void revokeAllByUserId(Long userId) {
        jdbc.update("""
                UPDATE refresh_tokens SET is_revoked = true
                WHERE user_id = ? AND is_revoked = false
                """, userId);
    }

    /**
     * Süresi dolmuş tokenları temizle.
     * Günlük scheduled job ile çalıştırılabilir.
     */
    public int deleteExpired() {
        return jdbc.update("""
                DELETE FROM refresh_tokens
                WHERE expires_at < NOW() OR is_revoked = true
                """);
    }
}