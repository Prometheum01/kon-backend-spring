package com.yokaiworks.kon_backend.profile.model.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Herkese açık profil sayfası response'u.
 * Email gibi hassas bilgiler yok.
 */
public record ProfileDto(
        Long            id,
        String          username,
        String          role,
        String          avatarUrl,
        String          bannerUrl,
        String          bio,
        String          pronouns,
        String          location,
        String          websiteUrl,
        StatsDto        stats,
        OffsetDateTime  joinedAt,

        // Giriş yapan kullanıcı bu profili görüyorsa
        Boolean         isFollowing     // null = giriş yapılmamış
) {
    public record StatsDto(
            int        animeCount,
            int        mangaCount,
            int        episodesWatched,
            int        chaptersRead,
            BigDecimal meanScore
    ) {}
}