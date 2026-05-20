package com.yokaiworks.kon_backend.comment.model.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * media_ratings tablosunu temsil eder.
 * Şimdilik sadece overall kullanılıyor.
 * Alt puanlar (story, animation vs.) ileride aktif olacak.
 */
public record MediaRating(
        Long           id,
        int            mediaId,
        Long           userId,
        BigDecimal     overall,
        BigDecimal     story,
        BigDecimal     animation,
        BigDecimal     music,
        BigDecimal     characters,
        BigDecimal     enjoyment,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {}