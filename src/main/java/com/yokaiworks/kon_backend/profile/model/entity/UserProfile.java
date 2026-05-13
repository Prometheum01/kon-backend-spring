package com.yokaiworks.kon_backend.profile.model.entity;

import java.time.OffsetDateTime;

/**
 * Kullanıcı profil bilgileri.
 * users tablosundan JOIN ile çekilir.
 */
public record UserProfile(
        Long            id,
        String          username,
        String          email,
        String          role,
        boolean         isEmailVerified,
        boolean         isActive,

        // Profil bilgileri
        String          avatarUrl,
        String          bannerUrl,
        String          bio,
        String          pronouns,
        String          location,
        String          websiteUrl,

        OffsetDateTime  createdAt,
        OffsetDateTime  updatedAt
) {}