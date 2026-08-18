package com.yokaiworks.kon_backend.auth.repository;

import com.yokaiworks.kon_backend.auth.model.entity.User;
import com.yokaiworks.kon_backend.auth.model.entity.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class UserRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<User> userMapper = (rs, rowNum) -> new User(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("email"),
            rs.getString("password_hash"),
            UserRole.valueOf(rs.getString("role")),
            rs.getBoolean("is_email_verified"),
            rs.getBoolean("is_active"),
            rs.getObject("created_at", java.time.OffsetDateTime.class),
            rs.getObject("updated_at", java.time.OffsetDateTime.class)
    );

    public User save(String username, String email, String passwordHash) {
        Long id = jdbc.queryForObject("""
                INSERT INTO users (username, email, password_hash)
                VALUES (?, ?, ?)
                RETURNING id
                """,
                Long.class,
                username, email, passwordHash
        );
        return findById(id).orElseThrow();
    }

    public Optional<User> findById(Long id) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM users WHERE id = ?",
                    userMapper, id
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    public Optional<User> findByEmail(String email) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM users WHERE LOWER(email) = LOWER(?)",
                    userMapper, email
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    public Optional<User> findByUsername(String username) {
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM users WHERE LOWER(username) = LOWER(?)",
                    userMapper, username
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    /**
     * E-posta veya username ile arama — login için kullanılır.
     */
    public Optional<User> findByUsernameOrEmail(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(jdbc.queryForObject(
                    "SELECT * FROM users WHERE LOWER(email) = LOWER(?) OR LOWER(username) = LOWER(?)",
                    userMapper, identifier, identifier
            ));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    public boolean existsByEmail(String email) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE LOWER(email) = LOWER(?)",
                Integer.class, email
        );
        return count != null && count > 0;
    }

    public boolean existsByUsername(String username) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE LOWER(username) = LOWER(?)",
                Integer.class, username
        );
        return count != null && count > 0;
    }

    public void setEmailVerified(Long userId) {
        jdbc.update("""
                UPDATE users SET is_email_verified = true, updated_at = NOW()
                WHERE id = ?
                """, userId);
    }

    public void updatePassword(Long userId, String newPasswordHash) {
        jdbc.update("""
                UPDATE users SET password_hash = ?, updated_at = NOW()
                WHERE id = ?
                """, newPasswordHash, userId);
    }
}