package com.yokaiworks.kon_backend.list.model.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Kullanıcının listesindeki bir media kaydı.
 * Media'nın temel bilgileri de dahil.
 */
public record MediaEntryDto(
        Long        id,
        int         mediaId,
        String      status,
        BigDecimal  score,
        int         progress,
        int         progressVolumes,
        int         repeatCount,
        String      notes,
        boolean     isPrivate,
        LocalDate   startedAt,
        LocalDate   finishedAt,
        OffsetDateTime updatedAt,

        // Media özet bilgisi
        MediaSummaryDto media
) {
    public record MediaSummaryDto(
            int    id,
            String type,
            String format,
            String status,
            String titleRomaji,
            String titleEnglish,
            String coverImageMedium,
            String coverColor,
            Integer episodes,
            Integer chapters,
            Integer seasonYear,
            Integer startYear
    ) {}
}