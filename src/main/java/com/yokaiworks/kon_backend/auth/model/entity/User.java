package com.yokaiworks.kon_backend.auth.model.entity;

import java.time.OffsetDateTime;

public record User(
        Long id,
        String username,
        String email,
        String passwordHash,
        UserRole role,
        boolean isEmailVerified,
        boolean isActive,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean isMod() {
        return role == UserRole.MOD || role == UserRole.ADMIN;
    }
}
