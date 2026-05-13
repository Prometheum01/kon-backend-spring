package com.yokaiworks.kon_backend.profile.model.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Kullanıcı istatistikleri — cache tablosu.
 * Liste değişince güncellenir.
 */
public record UserStats(
        Long        userId,
        int         animeCount,
        int         mangaCount,
        int         episodesWatched,
        int         chaptersRead,
        BigDecimal  meanScore,
        OffsetDateTime updatedAt
) {}