package com.yokaiworks.kon_backend.media.model.entity;

import java.time.OffsetDateTime;

public record Media(
        int id,
        Integer idMal,
        String type,              // ANIME | MANGA
        String format,            // TV | MOVIE | OVA | MANGA ...
        String status,            // FINISHED | RELEASING ...
        String source,            // ORIGINAL | MANGA | LIGHT_NOVEL ...
        String countryOfOrigin,
        boolean isAdult,
        String hashtag,

        // Başlıklar
        String titleRomaji,
        String titleEnglish,
        String titleNative,

        // Açıklama
        String description,

        // Görsel
        String coverImageExtraLarge,
        String coverImageLarge,
        String coverImageMedium,
        String coverColor,
        String bannerImage,

        // Trailer
        String trailerId,
        String trailerSite,
        String trailerThumbnail,

        // Anime-specific
        Integer episodes,
        Integer duration,
        String season,
        Integer seasonYear,
        Integer seasonInt,

        // Manga-specific
        Integer chapters,
        Integer volumes,

        // Tarihler
        Integer startYear,
        Integer startMonth,
        Integer startDay,
        Integer endYear,
        Integer endMonth,
        Integer endDay,

        // Skorlar
        Integer averageScore,
        Integer meanScore,
        Double malScore,
        Integer malScoredBy,
        Integer popularity,
        Integer favourites,
        Integer trending,

        String siteUrl,
        Integer anilistUpdatedAt,
        OffsetDateTime syncedAt
) {}