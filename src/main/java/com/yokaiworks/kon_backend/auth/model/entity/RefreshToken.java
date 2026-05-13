package com.yokaiworks.kon_backend.auth.model.entity;

import java.time.OffsetDateTime;

public record RefreshToken(
        Long id,
        Long userId,
        String tokenHash,
        String deviceInfo,
        String ipAddress,
        OffsetDateTime expiresAt,
        OffsetDateTime createdAt,
        OffsetDateTime lastUsedAt,
        boolean isRevoked
) {
    public boolean isExpired() {
        return OffsetDateTime.now().isAfter(expiresAt);
    }

    public boolean isValid() {
        return !isRevoked && !isExpired();
    }
}
